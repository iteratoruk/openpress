/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 The Open Press Project
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA  02111-1307  USA
 */
package org.openpress.journal;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.iterator.queue.Job;
import com.iterator.queue.JobQueue;
import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.StatementFile;

import org.openpress.Tables;
import org.openpress.account.Account;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Papers submitted to journals, and who may see them (note
 * SUBMIT-1).  (com.iterator.sql.Work, a transaction's piece of work,
 * is written in full here: Work is the paper.)
 */
public class Submissions {

    private Database database;
    private Works works;
    private JobQueue mail = new JobQueue("mail");

    public Submissions(Database database, Works works) {
        this.database = database;
        this.works = works;
    }

    /** The statements this needs, for the mapper of its database. */
    public static StatementFile statements() {
        return Tables.file(Submissions.class, "submissions.sql");
    }

    /**
     * Stores the manuscript as a new work submitted to the journal by
     * the person of the account, and queues the letters (4.6, 5): all
     * of it or nothing.
     *
     * @return the work
     * @exception IllegalArgumentException if there is no such journal
     *            or the manuscript is not fit to be stored
     */
    public Work submit(final Account by, final String code,
                       final Manuscript manuscript) {
        return (Work) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Journal journal = Journals.named(session, code);
                if (journal == null) {
                    throw new IllegalArgumentException("there is no journal "
                                                       + code);
                }
                Work work = works.submit(session, manuscript,
                                         new Integer(by.getPersonNo()));
                // A proof for the author and the editors (TYPESET-1, 3.1).
                Typesettings.queue(session, work.getHandle(), 1);
                Submission submission = new Submission();
                submission.setWorkNo(work.getWorkNo());
                submission.setJournalNo(journal.getJournalNo());
                submission.setPersonNo(by.getPersonNo());
                session.update("submission.insert", submission);
                Submission stored = ofWork(session, work.getWorkNo());

                Map received = letter("submission-received", stored);
                received.put("to", by.getAddress());
                received.put("name", stored.getSubmitter());
                queue(session, received);
                List editors = Journals.editors(session,
                                                journal.getJournalNo());
                for (int i = 0; i < editors.size(); i++) {
                    Editor editor = (Editor) editors.get(i);
                    Map arrived = letter("submission-arrived", stored);
                    arrived.put("to", editor.getAddress());
                    arrived.put("name", editor.getName());
                    arrived.put("submitter", stored.getSubmitter());
                    queue(session, arrived);
                }
                return work;
            }
        });
    }

    /** The submission of a work, or null if it was never submitted. */
    public Submission ofWork(final int workNo) {
        return (Submission) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return ofWork(session, workNo);
            }
        });
    }

    /** A person's submissions, the latest first (6.3). */
    public List ofPerson(int personNo) {
        final Submission asked = new Submission();
        asked.setPersonNo(personNo);
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return session.query("submission.ofPerson", asked,
                                     Submission.class);
            }
        });
    }

    /** What was submitted to a journal, the latest first (EDITOR-1, 3.3). */
    public List toJournal(int journalNo) {
        final Submission asked = new Submission();
        asked.setJournalNo(journalNo);
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return session.query("submission.toJournal", asked,
                                     Submission.class);
            }
        });
    }

    /**
     * Whether the holder of the account may see the work: its
     * submitter, an editor of the journal it was submitted to (6.1),
     * or somebody who has agreed to review it (REVIEW-1, 6.1).
     * Nobody may see a work that was never submitted.
     *
     * @param account null for nobody signed in
     */
    public boolean maySee(final Account account, final Work work) {
        if (account == null) {
            return false;
        }
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Submission submission = ofWork(session, work.getWorkNo());
                if (submission == null) {
                    return Boolean.FALSE;
                }
                if (submission.getPersonNo() == account.getPersonNo()) {
                    return Boolean.TRUE;
                }
                Editor asked = new Editor();
                asked.setJournalNo(submission.getJournalNo());
                asked.setPersonNo(account.getPersonNo());
                if (session.queryOne("editor.one", asked,
                                     Editor.class) != null) {
                    return Boolean.TRUE;
                }
                return new Boolean(Reviews.isReviewer(session,
                        work.getWorkNo(), account.getPersonNo()));
            }
        });
        return may.booleanValue();
    }

    public static Submission ofWork(DatabaseSession session, int workNo) {
        Submission asked = new Submission();
        asked.setWorkNo(workNo);
        return (Submission) session.queryOne("submission.ofWork", asked,
                                             Submission.class);
    }

    private static Map letter(String message, Submission submission) {
        Map letter = new HashMap();
        letter.put("message", message);
        letter.put("title", submission.getTitle());
        letter.put("journal", submission.getJournalTitle());
        letter.put("handle", submission.getHandle());
        return letter;
    }

    private void queue(DatabaseSession session, Map letter) {
        Job job = new Job();
        job.writeBody(letter);
        mail.put(session, job);
    }
}
