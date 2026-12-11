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

import java.util.ArrayList;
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
 * The corrections of articles: signed statements published beside an
 * article, which is itself never altered (note CORRECT-1, whose
 * sections these are).  The author proposes one and an editor of the
 * work publishes or declines it; an editor may write one too.
 * (com.iterator.sql.Work, a transaction's piece of work, is written
 * in full here: Work is the paper.)
 *
 * <pre>
 *     if (corrections.mayPropose(author, work)
 *             &amp;&amp; corrections.pending(work) == null
 *             &amp;&amp; corrections.objections(words).isEmpty()) {
 *         corrections.propose(author, work, words);  // and letters
 *     }
 * </pre>
 */
public class Corrections {

    /** The answers of the form of 4.2. */
    public static final String PUBLISH = "publish";
    public static final String DECLINE = "decline";

    /** The longest correction, in characters (3.2). */
    static final int LONGEST_WORDS = 10000;

    /** The longest words of an editor who declines one (4.2). */
    static final int LONGEST_REASON = 2000;

    private Database database;
    private JobQueue mail = new JobQueue("mail");

    public Corrections(Database database) {
        this.database = database;
    }

    /**
     * The statements this needs, for the mapper of its database,
     * which must have those of the decisions, the journals and the
     * issues too.
     */
    public static StatementFile statements() {
        return Tables.file(Corrections.class, "corrections.sql");
    }

    /**
     * Whether the holder of the account may propose a correction of
     * the work: they submitted it, and it is published (3.1).
     *
     * @param account null for nobody signed in
     */
    public boolean mayPropose(final Account account, final Work work) {
        if (account == null) {
            return false;
        }
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(mayPropose(session, account, work));
            }
        });
        return may.booleanValue();
    }

    /**
     * Whether the holder of the account may publish a correction of
     * the work, their own or one proposed: one of the editors of the
     * work, once it is published (3.1, 4.2).
     *
     * @param account null for nobody signed in
     */
    public boolean mayPublish(final Account account, final Work work) {
        if (account == null) {
            return false;
        }
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(mayPublish(session, account, work));
            }
        });
        return may.booleanValue();
    }

    /**
     * The correction of a work that its author has proposed and no
     * editor has answered; null if none waits (3.4).
     */
    public Correction pending(final Work work) {
        return (Correction) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return pending(session, work.getWorkNo());
            }
        });
    }

    /**
     * What is wrong with a correction as it was written: words for
     * its writer under "words".  Empty when it will do (3.2).
     */
    public Map objections(String words) {
        Map objections = new HashMap();
        int length = Reviews.kept(words).length();
        if (length == 0) {
            objections.put("words", "Please write the correction here.");
        } else if (length > LONGEST_WORDS) {
            objections.put("words", "That is too long for us: "
                    + LONGEST_WORDS + " characters is the most, and this is "
                    + length + ".");
        }
        return objections;
    }

    /**
     * What is wrong with an editor's answer as it came back: words
     * under "answer" and "reason".  Empty when it will do (4.2).
     *
     * @param answer PUBLISH or DECLINE
     * @param reason the words to the author, read only when the
     *        correction is declined
     */
    public Map answerObjections(String answer, String reason) {
        Map objections = new HashMap();
        if (!PUBLISH.equals(answer) && !DECLINE.equals(answer)) {
            objections.put("answer", "Please say which of the two it is"
                                     + " to be.");
        }
        if (DECLINE.equals(answer)) {
            int length = Reviews.kept(reason).length();
            if (length == 0) {
                objections.put("reason", "Please tell the author why, and"
                                         + " what would do.");
            } else if (length > LONGEST_REASON) {
                objections.put("reason", "That is too long for us: "
                        + LONGEST_REASON + " characters is the most, and"
                        + " this is " + length + ".");
            }
        }
        return objections;
    }

    /**
     * Stores a correction that the author of a work proposes, and
     * tells the editors of the work (3.5).
     *
     * @return the correction; null, with nothing stored, if they may
     *         not propose one or one of theirs still waits (3.4)
     * @exception IllegalArgumentException if the words will not do
     */
    public Correction propose(final Account author, final Work work,
                              String words) {
        final String kept = wordsInOrder(words);
        if (author == null) {
            return null;
        }
        return (Correction) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                // Of two sent at once the second waits here, and then
                // finds one waiting (3.4).
                Work held = Works.lock(session, work.getHandle());
                if (held == null || !mayPropose(session, author, held)
                        || pending(session, held.getWorkNo()) != null) {
                    return null;
                }
                Person person = person(session, author);
                Correction correction = signed(session, held, person, kept);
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
                    Map letter = about("correction-proposed", submission);
                    letter.put("to", editor.getAddress());
                    letter.put("name", editor.getName());
                    letter.put("author", person.getName());
                    letter.put("number",
                               new Integer(correction.getAssertionNo()));
                    queue(session, letter);
                }
                return numbered(session, held.getWorkNo(),
                                correction.getAssertionNo());
            }
        });
    }

    /**
     * Stores a correction that one of the editors of a work signs,
     * publishes it, and tells the author (3.6).
     *
     * @return the correction; null, with nothing stored, if they are
     *         not an editor of the work or it is not published
     * @exception IllegalArgumentException if the words will not do
     */
    public Correction correct(final Account editor, final Work work,
                              String words) {
        final String kept = wordsInOrder(words);
        if (editor == null) {
            return null;
        }
        return (Correction) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Work held = Works.lock(session, work.getHandle());
                if (held == null || !mayPublish(session, editor, held)) {
                    return null;
                }
                Person person = person(session, editor);
                Correction correction = signed(session, held, person, kept);
                return published(session, held, correction, person, false);
            }
        });
    }

    /**
     * Publishes a correction that was proposed, for one of the
     * editors of the work, and tells its author (4.4).
     *
     * @return the correction; null, with nothing stored, if they are
     *         not an editor of the work, or it is not a correction
     *         of the work that awaits its answer (4.6)
     */
    public Correction publish(final Account editor, final Work work,
                              final int assertionNo) {
        if (editor == null) {
            return null;
        }
        return (Correction) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                // Of two editors answering at once the second waits
                // here, and then finds it answered (4.6).
                Work held = Works.lock(session, work.getHandle());
                Correction correction = held == null ? null
                        : numbered(session, held.getWorkNo(), assertionNo);
                if (correction == null || correction.getOutcome() != null
                        || !mayPublish(session, editor, held)) {
                    return null;
                }
                return published(session, held, correction,
                                 person(session, editor), true);
            }
        });
    }

    /**
     * Declines a correction that was proposed, for one of the
     * editors of the work, and tells its author that there is an
     * answer (4.5).
     *
     * @return the correction; null, with nothing stored, as for
     *         publish
     * @exception IllegalArgumentException if the reason will not do
     */
    public Correction decline(final Account editor, final Work work,
                              final int assertionNo, String reason) {
        Map objections = answerObjections(DECLINE, reason);
        if (!objections.isEmpty()) {
            throw new IllegalArgumentException(
                    "the answer is not in order: " + objections);
        }
        if (editor == null) {
            return null;
        }
        final String kept = Reviews.kept(reason);
        return (Correction) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Work held = Works.lock(session, work.getHandle());
                Correction correction = held == null ? null
                        : numbered(session, held.getWorkNo(), assertionNo);
                if (correction == null || correction.getOutcome() != null
                        || !mayPublish(session, editor, held)) {
                    return null;
                }
                Person person = person(session, editor);
                correction.setOutcome(Correction.DECLINED);
                correction.setNumber(null);
                correction.setReason(kept);
                correction.setAnsweredBy(new Integer(editor.getPersonNo()));
                session.update("correction.answer", correction);

                Submission submission = Submissions.ofWork(session,
                                                           held.getWorkNo());
                Map letter = about("correction-declined", submission);
                letter.put("to", author(session, held).getAddress());
                letter.put("name", submission.getSubmitter());
                letter.put("editor", person.getName());
                letter.put("number", new Integer(assertionNo));
                queue(session, letter);
                return numbered(session, held.getWorkNo(), assertionNo);
            }
        });
    }

    /**
     * A correction of a work with its words, if the holder of the
     * account may read it: anybody, once it is published; until
     * then, and if it was declined, the author and the editors of
     * the work (4.1, 5.1).
     *
     * @param reader null for nobody signed in
     * @param assertionNo the number of its assertion
     * @return null if there is none for them
     */
    public Correction read(final Account reader, final Work work,
                           final int assertionNo) {
        return (Correction) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Correction correction = numbered(session, work.getWorkNo(),
                                                 assertionNo);
                if (correction == null) {
                    return null;
                }
                if (!Correction.PUBLISHED.equals(correction.getOutcome())
                        && !privy(session, reader, work)) {
                    return null;
                }
                correction.setWords(Assertions.text(session, assertionNo));
                return correction;
            }
        });
    }

    /**
     * The published corrections of a work with their words, in the
     * order of their numbers: what anybody reads beside the article
     * (5.3).
     */
    public List published(final int workNo) {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                List all = all(session, workNo);
                List published = new ArrayList();
                // In the order of their numbers, which is not always
                // that in which they were signed.
                for (int number = 1; number <= all.size(); number++) {
                    for (int i = 0; i < all.size(); i++) {
                        Correction correction = (Correction) all.get(i);
                        if (correction.getNumber() != null
                                && correction.getNumber().intValue()
                                   == number) {
                            correction.setWords(Assertions.text(session,
                                    correction.getAssertionNo()));
                            published.add(correction);
                        }
                    }
                }
                return published;
            }
        });
    }

    /**
     * Every correction of a work, without its words, in the order in
     * which they were signed, for the author and the editors of the
     * work; for anybody else, none (5.7).
     *
     * @param reader null for nobody signed in
     */
    public List ofWork(final Account reader, final Work work) {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                if (!privy(session, reader, work)) {
                    return new ArrayList();
                }
                return all(session, work.getWorkNo());
            }
        });
    }

    // Within a transaction of the caller's.

    /** How many corrections of a work have been published (5.5). */
    static int published(DatabaseSession session, int workNo) {
        Correction asked = new Correction();
        asked.setWorkNo(workNo);
        return ((Correction) session.queryOne("correction.published", asked,
                Correction.class)).getNumber().intValue();
    }

    private String wordsInOrder(String words) {
        Map objections = objections(words);
        if (!objections.isEmpty()) {
            throw new IllegalArgumentException(
                    "the correction is not in order: " + objections);
        }
        return Reviews.kept(words);
    }

    private static boolean isPublished(DatabaseSession session, Work work) {
        Decision asked = new Decision();
        asked.setWorkNo(work.getWorkNo());
        return Work.PUBLISHED.equals(((Work) session.queryOne(
                "decision.state", asked, Work.class)).getState());
    }

    private static boolean mayPropose(DatabaseSession session,
                                      Account account, Work work) {
        Submission submission = Submissions.ofWork(session, work.getWorkNo());
        return submission != null
               && submission.getPersonNo() == account.getPersonNo()
               && isPublished(session, work);
    }

    private static boolean mayPublish(DatabaseSession session,
                                      Account account, Work work) {
        return Reviews.mayAsk(session, account, work)
               && isPublished(session, work);
    }

    /** Whether the reader is the author or an editor of the work. */
    private static boolean privy(DatabaseSession session, Account reader,
                                 Work work) {
        if (reader == null) {
            return false;
        }
        Submission submission = Submissions.ofWork(session, work.getWorkNo());
        return submission != null
               && (submission.getPersonNo() == reader.getPersonNo()
                   || Reviews.mayAsk(session, reader, work));
    }

    /** The correction of the author's that awaits its answer (3.4). */
    static Correction pending(DatabaseSession session, int workNo) {
        List all = all(session, workNo);
        for (int i = 0; i < all.size(); i++) {
            Correction correction = (Correction) all.get(i);
            if (correction.getOutcome() == null) {
                return correction;
            }
        }
        return null;
    }

    private static Person person(DatabaseSession session, Account account) {
        Person asked = new Person();
        asked.setPersonNo(account.getPersonNo());
        return (Person) session.queryOne("person.byNumber", asked,
                                         Person.class);
    }

    private static Account author(DatabaseSession session, Work work) {
        Decision of = new Decision();
        of.setWorkNo(work.getWorkNo());
        return (Account) session.queryOne("decision.author", of,
                                          Account.class);
    }

    /** Stores the assertion and the row of a correction just signed. */
    private static Correction signed(DatabaseSession session, Work held,
                                     Person person, String kept) {
        Assertion assertion = new Assertion();
        assertion.setKind(Assertion.CORRECTION);
        assertion.setWorkNo(held.getWorkNo());
        // It is about the revision that was published.
        assertion.setRevisionNo(Publications.ofWork(session,
                held.getWorkNo()).getRevisionNo());
        assertion.setPersonNo(person.getPersonNo());
        assertion.setSignedAs(person.getName());
        assertion.setBody(kept);
        assertion = Assertions.store(session, assertion);
        Correction correction = new Correction();
        correction.setAssertionNo(assertion.getAssertionNo());
        correction.setWorkNo(held.getWorkNo());
        session.update("correction.insert", correction);
        return correction;
    }

    /**
     * Puts a correction beside its article with the next number,
     * records it in the history of the work, and tells the author
     * (4.4).  The work is held by the caller, so the numbers are
     * given one at a time.
     *
     * @param proposed whether the author proposed it
     */
    private Correction published(DatabaseSession session, Work held,
                                 Correction correction, Person editor,
                                 boolean proposed) {
        int number = published(session, held.getWorkNo()) + 1;
        correction.setWorkNo(held.getWorkNo());
        correction.setOutcome(Correction.PUBLISHED);
        correction.setNumber(new Integer(number));
        correction.setReason(null);
        correction.setAnsweredBy(new Integer(editor.getPersonNo()));
        session.update("correction.answer", correction);
        Works.record(session, held, WorkEvent.CORRECTED, Work.PUBLISHED,
                     editor.getPersonNo());

        Submission submission = Submissions.ofWork(session,
                                                   held.getWorkNo());
        Map letter = about("correction-published", submission);
        letter.put("to", author(session, held).getAddress());
        letter.put("name", submission.getSubmitter());
        letter.put("by", proposed ? "author" : "editor");
        letter.put("editor", editor.getName());
        letter.put("number", new Integer(number));
        queue(session, letter);
        return numbered(session, held.getWorkNo(),
                        correction.getAssertionNo());
    }

    /**
     * Every correction of a work with what became of it, in the
     * order in which they were signed.
     */
    private static List all(DatabaseSession session, int workNo) {
        Correction asked = new Correction();
        asked.setWorkNo(workNo);
        List corrections = session.query("correction.ofWork", asked,
                                         Correction.class);
        if (corrections.isEmpty()) {
            return corrections;
        }
        List outcomes = session.query("correction.outcomes", asked,
                                      Correction.class);
        int submitter = Submissions.ofWork(session, workNo).getPersonNo();
        for (int i = 0; i < corrections.size(); i++) {
            Correction correction = (Correction) corrections.get(i);
            correction.setFromEditor(correction.getPersonNo() != submitter);
            for (int j = 0; j < outcomes.size(); j++) {
                Correction outcome = (Correction) outcomes.get(j);
                if (outcome.getAssertionNo()
                        == correction.getAssertionNo()) {
                    correction.setOutcome(outcome.getOutcome());
                    correction.setNumber(outcome.getNumber());
                    correction.setReason(outcome.getReason());
                    correction.setAnsweredBy(outcome.getAnsweredBy());
                    correction.setAnsweredAs(outcome.getAnsweredAs());
                    correction.setAnsweredAt(outcome.getAnsweredAt());
                }
            }
        }
        return corrections;
    }

    /** One correction of a work, without its words; null if none. */
    private static Correction numbered(DatabaseSession session, int workNo,
                                       int assertionNo) {
        List all = all(session, workNo);
        for (int i = 0; i < all.size(); i++) {
            Correction correction = (Correction) all.get(i);
            if (correction.getAssertionNo() == assertionNo) {
                return correction;
            }
        }
        return null;
    }

    private static Map about(String message, Submission submission) {
        Map letter = new HashMap();
        letter.put("message", message);
        letter.put("journal", submission.getJournalTitle());
        letter.put("title", submission.getTitle());
        letter.put("handle", submission.getHandle());
        return letter;
    }

    private void queue(DatabaseSession session, Map letter) {
        Job job = new Job();
        job.writeBody(letter);
        mail.put(session, job);
    }
}
