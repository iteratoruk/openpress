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

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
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
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Work;
import org.openpress.work.WorkEvent;
import org.openpress.work.Works;

/**
 * Papers passed for press by their authors, on the terms of
 * publication (note PRESS-1, whose sections these are).
 * (com.iterator.sql.Work, a transaction's piece of work, is written
 * in full here: Work is the paper.)
 *
 * <pre>
 *     Typesetting proof = passings.typesetting(work);
 *     if (passings.awaited(author, work) &amp;&amp; proof != null
 *             &amp;&amp; passings.objections(agreed).isEmpty()) {
 *         passings.pass(author, work, proof.getTypesettingNo());
 *     }
 * </pre>
 */
public class Passings {

    private static String terms;

    private Database database;
    private JobQueue mail = new JobQueue("mail");

    public Passings(Database database) {
        this.database = database;
    }

    /**
     * The statements this needs, for the mapper of its database,
     * which must have those of the decisions too.
     */
    public static StatementFile statements() {
        return Tables.file(Passings.class, "passings.sql");
    }

    /**
     * The terms of publication as an author now agrees to them: the
     * text terms.txt beside this class, as an assertion keeps it (4).
     */
    public static synchronized String terms() {
        if (terms == null) {
            InputStream in = Passings.class.getResourceAsStream("terms.txt");
            if (in == null) {
                throw new IllegalStateException("terms.txt is not with the"
                                                + " classes of Open Press");
            }
            try {
                try {
                    Reader reader = new InputStreamReader(in, "8859_1");
                    StringBuffer text = new StringBuffer();
                    char[] some = new char[1024];
                    for (int n = reader.read(some); n >= 0;
                             n = reader.read(some)) {
                        text.append(some, 0, n);
                    }
                    terms = Reviews.kept(text.toString());
                } finally {
                    in.close();
                }
            } catch (IOException e) {
                throw new IllegalStateException("terms.txt: " + e);
            }
        }
        return terms;
    }

    /**
     * Whether a passing is awaited of the holder of the account:
     * they submitted the work, and it is accepted and not yet passed
     * (5.1).
     *
     * @param account null for nobody signed in
     */
    public boolean awaited(final Account account, final Work work) {
        if (account == null) {
            return false;
        }
        Boolean awaited = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(awaited(session, account,
                                           work.getWorkNo()));
            }
        });
        return awaited.booleanValue();
    }

    /**
     * The latest typesetting of the latest revision of a work, whose
     * proof is what would be passed if it made one; null while that
     * revision waits to be typeset (5.2).
     */
    public Typesetting typesetting(final Work work) {
        return (Typesetting) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return latest(session, work.getWorkNo());
            }
        });
    }

    /**
     * What is wrong with the form as it came back: words for the
     * author under "agreed".  Empty when the box was ticked (5.3).
     */
    public Map objections(String agreed) {
        Map objections = new HashMap();
        if (!"yes".equals(agreed)) {
            objections.put("agreed", "Nothing is passed for press until"
                                     + " this box is ticked.");
        }
        return objections;
    }

    /**
     * Passes the proof of a work for press, for the holder of the
     * account, on the terms as they now are: stores the passing,
     * records it in the history of the work, and tells its editors
     * (5.5).
     *
     * @param typesettingNo the typesetting whose proof the author
     *        was shown
     * @return the passing; null, with nothing stored, if none is
     *         awaited of them, or that is not the proof of the work
     *         as it now is (5.4, 5.6)
     */
    public Passing pass(final Account author, final Work work,
                        final int typesettingNo) {
        if (author == null) {
            return null;
        }
        return (Passing) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                // Of two sent at once the second waits here, and then
                // finds nothing awaited (5.6).
                Work held = Works.lock(session, work.getHandle());
                if (held == null
                        || !awaited(session, author, held.getWorkNo())) {
                    return null;
                }
                Typesetting proof = latest(session, held.getWorkNo());
                if (proof == null
                        || !Typesetting.TYPESET.equals(proof.getOutcome())
                        || proof.getTypesettingNo() != typesettingNo) {
                    return null;
                }
                Person asked = new Person();
                asked.setPersonNo(author.getPersonNo());
                Person person = (Person) session.queryOne("person.byNumber",
                        asked, Person.class);
                Assertion assertion = new Assertion();
                assertion.setKind(Assertion.PASSING);
                assertion.setWorkNo(held.getWorkNo());
                assertion.setRevisionNo(proof.getRevisionNo());
                assertion.setPersonNo(author.getPersonNo());
                assertion.setSignedAs(person.getName());
                assertion.setBody(terms());
                assertion = Assertions.store(session, assertion);
                Passing passing = new Passing();
                passing.setAssertionNo(assertion.getAssertionNo());
                passing.setWorkNo(held.getWorkNo());
                passing.setTypesettingNo(typesettingNo);
                session.update("passing.insert", passing);
                Works.record(session, held, WorkEvent.PASSED, Work.PASSED,
                             author.getPersonNo());

                Submission submission = Submissions.ofWork(session,
                                                           held.getWorkNo());
                List editors = Journals.editors(session,
                                                submission.getJournalNo());
                for (int i = 0; i < editors.size(); i++) {
                    Editor editor = (Editor) editors.get(i);
                    // Not an editor of their own paper (REVIEW-1, 3.1).
                    if (editor.getPersonNo() == submission.getPersonNo()) {
                        continue;
                    }
                    Map letter = new HashMap();
                    letter.put("message", "passed-for-press");
                    letter.put("to", editor.getAddress());
                    letter.put("name", editor.getName());
                    letter.put("author", person.getName());
                    letter.put("journal", submission.getJournalTitle());
                    letter.put("title", submission.getTitle());
                    letter.put("handle", submission.getHandle());
                    letter.put("revision",
                               new Integer(proof.getRevisionNo()));
                    Job job = new Job();
                    job.writeBody(letter);
                    mail.put(session, job);
                }
                return ofWork(session, held.getWorkNo());
            }
        });
    }

    /**
     * The passing of a work, with the terms as they were signed, if
     * the holder of the account may read it: the person who signed
     * it and the editors of the work, and anybody once the work is
     * published (6.2; PUBLISH-1, 5.5).
     *
     * @param reader null for nobody signed in
     * @return null if there is none for them
     */
    public Passing read(final Account reader, final Work work) {
        return (Passing) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Passing passing = ofWork(session, work.getWorkNo());
                if (passing == null) {
                    return null;
                }
                // It is the statement on which the article is
                // published (PUBLISH-1, 5.5).
                Decision asked = new Decision();
                asked.setWorkNo(work.getWorkNo());
                boolean published = Work.PUBLISHED.equals(((Work)
                        session.queryOne("decision.state", asked,
                                         Work.class)).getState());
                if (!published && (reader == null
                        || (passing.getPersonNo() != reader.getPersonNo()
                            && !Reviews.mayAsk(session, reader, work)))) {
                    return null;
                }
                passing.setWords(Assertions.text(session,
                                                 passing.getAssertionNo()));
                return passing;
            }
        });
    }

    /** The passing of a work, without its words; null if it has none. */
    public Passing ofWork(final int workNo) {
        return (Passing) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return ofWork(session, workNo);
            }
        });
    }

    // Within a transaction of the caller's.

    static Passing ofWork(DatabaseSession session, int workNo) {
        Passing asked = new Passing();
        asked.setWorkNo(workNo);
        return (Passing) session.queryOne("passing.ofWork", asked,
                                          Passing.class);
    }

    private static boolean awaited(DatabaseSession session, Account account,
                                   int workNo) {
        Submission submission = Submissions.ofWork(session, workNo);
        if (submission == null
                || submission.getPersonNo() != account.getPersonNo()) {
            return false;
        }
        Decision asked = new Decision();
        asked.setWorkNo(workNo);
        return Work.ACCEPTED.equals(((Work) session.queryOne(
                "decision.state", asked, Work.class)).getState());
    }

    private static Typesetting latest(DatabaseSession session, int workNo) {
        Decision asked = new Decision();
        asked.setWorkNo(workNo);
        int revision = ((Decision) session.queryOne(
                "decision.latestRevision", asked,
                Decision.class)).getRevisionNo();
        return Typesettings.latest(session, workNo, revision);
    }
}
