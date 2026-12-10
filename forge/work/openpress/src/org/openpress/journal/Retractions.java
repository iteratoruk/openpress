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
import org.openpress.account.Person;
import org.openpress.assertion.Assertion;
import org.openpress.assertion.Assertions;
import org.openpress.work.Work;
import org.openpress.work.WorkEvent;
import org.openpress.work.Works;

/**
 * The retractions of articles: a notice signed by one of the editors
 * of a work, for the editors of its journal, and published beside
 * the article, which stays where it is and is marked (note
 * RETRACT-1, whose sections these are).  (com.iterator.sql.Work, a
 * transaction's piece of work, is written in full here: Work is the
 * paper.)
 *
 * <pre>
 *     if (retractions.mayRetract(editor, work)
 *             &amp;&amp; retractions.objections(words).isEmpty()) {
 *         retractions.retract(editor, work, words);  // and letters
 *     }
 * </pre>
 */
public class Retractions {

    /** The longest notice, in characters (3.2). */
    static final int LONGEST_WORDS = 10000;

    private Database database;
    private JobQueue mail = new JobQueue("mail");

    public Retractions(Database database) {
        this.database = database;
    }

    /**
     * The statements this needs, for the mapper of its database,
     * which must have those of the decisions, the journals and the
     * issues too.
     */
    public static StatementFile statements() {
        return Tables.file(Retractions.class, "retractions.sql");
    }

    /**
     * Whether the holder of the account may retract the article of
     * the work: one of the editors of the work, once it is published
     * and while it is not retracted (3.1, 3.4).
     *
     * @param account null for nobody signed in
     */
    public boolean mayRetract(final Account account, final Work work) {
        if (account == null) {
            return false;
        }
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(mayRetract(session, account, work));
            }
        });
        return may.booleanValue();
    }

    /**
     * What is wrong with a notice as it was written: words for its
     * writer under "words".  Empty when it will do (3.2).
     */
    public Map objections(String words) {
        Map objections = new HashMap();
        int length = Reviews.kept(words).length();
        if (length == 0) {
            objections.put("words", "Please write the notice here.");
        } else if (length > LONGEST_WORDS) {
            objections.put("words", "That is too long for us: "
                    + LONGEST_WORDS + " characters is the most, and this is "
                    + length + ".");
        }
        return objections;
    }

    /**
     * Retracts the article of a work for one of the editors of the
     * work: stores the notice they sign, records it in the history
     * of the work, and tells the author and the other editors of the
     * work (3.5, 3.6).
     *
     * @return the retraction; null, with nothing stored, if they may
     *         not retract it (3.1, 3.4)
     * @exception IllegalArgumentException if the notice will not do
     */
    public Retraction retract(final Account editor, final Work work,
                              String words) {
        Map objections = objections(words);
        if (!objections.isEmpty()) {
            throw new IllegalArgumentException(
                    "the notice is not in order: " + objections);
        }
        if (editor == null) {
            return null;
        }
        final String kept = Reviews.kept(words);
        return (Retraction) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                // Of two editors signing at once the second waits
                // here, and then finds the article retracted (3.4).
                Work held = Works.lock(session, work.getHandle());
                if (held == null || !mayRetract(session, editor, held)) {
                    return null;
                }
                Person person = person(session, editor);
                Assertion assertion = new Assertion();
                assertion.setKind(Assertion.RETRACTION);
                assertion.setWorkNo(held.getWorkNo());
                // It is about the revision that was published.
                assertion.setRevisionNo(Publications.ofWork(session,
                        held.getWorkNo()).getRevisionNo());
                assertion.setPersonNo(person.getPersonNo());
                assertion.setSignedAs(person.getName());
                assertion.setBody(kept);
                assertion = Assertions.store(session, assertion);
                Retraction retraction = new Retraction();
                retraction.setAssertionNo(assertion.getAssertionNo());
                retraction.setWorkNo(held.getWorkNo());
                session.update("retraction.insert", retraction);
                // Still an article of its issue (3.5).
                Works.record(session, held, WorkEvent.RETRACTED,
                             Work.PUBLISHED, editor.getPersonNo());

                Submission submission = Submissions.ofWork(session,
                                                           held.getWorkNo());
                Decision of = new Decision();
                of.setWorkNo(held.getWorkNo());
                Account author = (Account) session.queryOne(
                        "decision.author", of, Account.class);
                Map letter = about(submission, person);
                letter.put("to", author.getAddress());
                letter.put("name", submission.getSubmitter());
                letter.put("yours", "yes");
                queue(session, letter);
                List editors = Journals.editors(session,
                                                submission.getJournalNo());
                for (int i = 0; i < editors.size(); i++) {
                    Editor other = (Editor) editors.get(i);
                    // The author has been told, and the signer knows.
                    if (other.getPersonNo() == submission.getPersonNo()
                            || other.getPersonNo() == editor.getPersonNo()) {
                        continue;
                    }
                    letter = about(submission, person);
                    letter.put("to", other.getAddress());
                    letter.put("name", other.getName());
                    letter.put("yours", "no");
                    queue(session, letter);
                }
                return ofWork(session, held.getWorkNo());
            }
        });
    }

    /**
     * The retraction of a work with its notice, which anybody may
     * read; null if its article is not retracted (4.1).
     */
    public Retraction ofWork(final int workNo) {
        return (Retraction) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Retraction retraction = ofWork(session, workNo);
                if (retraction != null) {
                    retraction.setWords(Assertions.text(session,
                            retraction.getAssertionNo()));
                }
                return retraction;
            }
        });
    }

    // Within a transaction of the caller's.

    /** The retraction of a work, without its notice; null if none. */
    static Retraction ofWork(DatabaseSession session, int workNo) {
        Retraction asked = new Retraction();
        asked.setWorkNo(workNo);
        return (Retraction) session.queryOne("retraction.ofWork", asked,
                                             Retraction.class);
    }

    private static boolean mayRetract(DatabaseSession session,
                                      Account account, Work work) {
        Decision asked = new Decision();
        asked.setWorkNo(work.getWorkNo());
        return Reviews.mayAsk(session, account, work)
               && Work.PUBLISHED.equals(((Work) session.queryOne(
                       "decision.state", asked, Work.class)).getState())
               && ofWork(session, work.getWorkNo()) == null;
    }

    private static Person person(DatabaseSession session, Account account) {
        Person asked = new Person();
        asked.setPersonNo(account.getPersonNo());
        return (Person) session.queryOne("person.byNumber", asked,
                                         Person.class);
    }

    private static Map about(Submission submission, Person editor) {
        Map letter = new HashMap();
        letter.put("message", "article-retracted");
        letter.put("journal", submission.getJournalTitle());
        letter.put("title", submission.getTitle());
        letter.put("handle", submission.getHandle());
        letter.put("editor", editor.getName());
        return letter;
    }

    private void queue(DatabaseSession session, Map letter) {
        Job job = new Job();
        job.writeBody(letter);
        mail.put(session, job);
    }
}
