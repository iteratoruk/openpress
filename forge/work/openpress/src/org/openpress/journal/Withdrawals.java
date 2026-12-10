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
 * The withdrawing of papers before they are published (note
 * WITHDRAW-1, whose sections these are): by the author alone until
 * the proof is passed for press, and after that by the author's
 * asking and an editor's release.  (com.iterator.sql.Work, a
 * transaction's piece of work, is written in full here: Work is the
 * paper.)
 *
 * <pre>
 *     String occasion = withdrawals.occasion(author, work);
 *     if (occasion != null
 *             &amp;&amp; withdrawals.objections(occasion, agreed, words)
 *                           .isEmpty()) {
 *         withdrawals.withdraw(author, work, words);  // and letters
 *     }
 * </pre>
 */
public class Withdrawals {

    /** The occasion on which the author withdraws the paper alone (3.1). */
    public static final String WITHDRAW = "withdraw";

    /** The occasion on which the author can only ask (3.2). */
    public static final String ASK = "ask";

    /** The longest words to the editors, in characters (4.2). */
    static final int LONGEST_WORDS = 2000;

    private Database database;
    private JobQueue mail = new JobQueue("mail");

    public Withdrawals(Database database) {
        this.database = database;
    }

    /**
     * The statements this needs, for the mapper of its database,
     * which must have those of the decisions, the journals and the
     * reviews too.
     */
    public static StatementFile statements() {
        return Tables.file(Withdrawals.class, "withdrawals.sql");
    }

    /**
     * What the holder of the account may do about withdrawing the
     * work: WITHDRAW, ASK, or null for nothing (3).
     *
     * @param account null for nobody signed in
     */
    public String occasion(final Account account, final Work work) {
        if (account == null) {
            return null;
        }
        return (String) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return occasion(session, account, work.getWorkNo());
            }
        });
    }

    /**
     * What is wrong with the form of withdrawing as it came back:
     * words for the author under "agreed" and "words".  Empty when
     * it will do (4.2).
     *
     * @param occasion WITHDRAW or ASK
     * @param agreed the box, "yes" when ticked
     * @param words what the author says to the editors
     */
    public Map objections(String occasion, String agreed, String words) {
        Map objections = new HashMap();
        if (!"yes".equals(agreed)) {
            objections.put("agreed", ASK.equals(occasion)
                    ? "Please tick the box if you ask for the paper to be"
                      + " released."
                    : "Please tick the box if you withdraw the paper.");
        }
        int length = Reviews.kept(words).length();
        if (length == 0 && ASK.equals(occasion)) {
            objections.put("words", "Please tell the editors why: it is"
                                    + " for them to judge.");
        } else if (length > LONGEST_WORDS) {
            objections.put("words", "That is too long for us: "
                    + LONGEST_WORDS + " characters is the most, and this is "
                    + length + ".");
        }
        return objections;
    }

    /**
     * Stores the author's withdrawal of a work.  Before the proof is
     * passed for press it takes effect and the editors and reviewers
     * are told (4.3, 6); after that it is put to the editors (4.4).
     *
     * @return the withdrawal; null, with nothing stored, if the
     *         holder of the account may neither withdraw nor ask
     * @exception IllegalArgumentException if the words will not do
     *            for the occasion
     */
    public Withdrawal withdraw(final Account author, final Work work,
                               String words) {
        String occasion = occasion(author, work);
        if (occasion == null) {
            return null;
        }
        Map objections = objections(occasion, "yes", words);
        if (!objections.isEmpty()) {
            throw new IllegalArgumentException(
                    "the withdrawal is not in order: " + objections);
        }
        final String kept = Reviews.kept(words);
        final String expected = occasion;
        return (Withdrawal) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                // Of an author and an editor acting at once the second
                // waits here, and then finds the paper as the first
                // left it.
                Work held = Works.lock(session, work.getHandle());
                if (held == null || !expected.equals(
                        occasion(session, author, held.getWorkNo()))) {
                    return null;
                }
                Person person = person(session, author);
                Decision of = new Decision();
                of.setWorkNo(held.getWorkNo());
                Assertion assertion = new Assertion();
                assertion.setKind(Assertion.WITHDRAWAL);
                assertion.setWorkNo(held.getWorkNo());
                assertion.setRevisionNo(((Decision) session.queryOne(
                        "decision.latestRevision", of, Decision.class))
                        .getRevisionNo());
                assertion.setPersonNo(person.getPersonNo());
                assertion.setSignedAs(person.getName());
                assertion.setBody(kept);
                assertion = Assertions.store(session, assertion);
                Withdrawal withdrawal = new Withdrawal();
                withdrawal.setAssertionNo(assertion.getAssertionNo());
                withdrawal.setWorkNo(held.getWorkNo());
                withdrawal.setEffect(WITHDRAW.equals(expected)
                        ? Withdrawal.WITHDRAWN : Withdrawal.ASKED);
                session.update("withdrawal.insert", withdrawal);

                Submission submission = Submissions.ofWork(session,
                                                           held.getWorkNo());
                if (ASK.equals(expected)) {
                    toEditors(session, "withdrawal-asked", submission,
                              person);
                    return ofWork(session, held.getWorkNo());
                }
                // Who is reviewing it, as things stood before it was
                // withdrawn (6.2).
                List requests = Reviews.ofWork(session, held.getWorkNo());
                Works.record(session, held, WorkEvent.WITHDRAWN,
                             Work.WITHDRAWN, author.getPersonNo());
                toEditors(session, "paper-withdrawn", submission, person);
                for (int i = 0; i < requests.size(); i++) {
                    ReviewRequest request = (ReviewRequest) requests.get(i);
                    String standing = request.getStanding();
                    boolean reviewed = request.getReview() != null;
                    if (request.isClosed()
                            || (!reviewed
                                && !ReviewRequest.AGREED.equals(standing)
                                && !ReviewRequest.ASKED.equals(standing))) {
                        continue;
                    }
                    Map letter = about("review-withdrawn", submission);
                    letter.put("to", request.getAddress());
                    letter.put("name", request.getName());
                    letter.put("reviewed", reviewed ? "yes" : "no");
                    queue(session, letter);
                }
                return ofWork(session, held.getWorkNo());
            }
        });
    }

    /**
     * Whether the holder of the account may release the work: one of
     * its editors, while it is passed for press and its author has
     * asked (5.1).
     *
     * @param account null for nobody signed in
     */
    public boolean mayRelease(final Account account, final Work work) {
        if (account == null) {
            return false;
        }
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(mayRelease(session, account, work));
            }
        });
        return may.booleanValue();
    }

    /**
     * Releases a work whose author has asked, for one of its
     * editors, and tells the author (5.2).
     *
     * @return the withdrawal, now in effect; null, with nothing
     *         stored, if they may not release it
     */
    public Withdrawal release(final Account editor, final Work work) {
        if (editor == null) {
            return null;
        }
        return (Withdrawal) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                // Of one editor releasing and another publishing at
                // once the second waits here, and finds it done.
                Work held = Works.lock(session, work.getHandle());
                if (held == null || !mayRelease(session, editor, held)) {
                    return null;
                }
                Withdrawal withdrawal = ofWork(session, held.getWorkNo());
                withdrawal.setReleasedBy(new Integer(editor.getPersonNo()));
                session.update("release.insert", withdrawal);
                Works.record(session, held, WorkEvent.WITHDRAWN,
                             Work.WITHDRAWN, editor.getPersonNo());

                Submission submission = Submissions.ofWork(session,
                                                           held.getWorkNo());
                Decision of = new Decision();
                of.setWorkNo(held.getWorkNo());
                Account author = (Account) session.queryOne(
                        "decision.author", of, Account.class);
                Map letter = about("paper-released", submission);
                letter.put("to", author.getAddress());
                letter.put("name", submission.getSubmitter());
                letter.put("editor", person(session, editor).getName());
                queue(session, letter);
                return ofWork(session, held.getWorkNo());
            }
        });
    }

    /**
     * The withdrawal of a work with what its author wrote, for the
     * author and the editors of the work; null if there is none, or
     * none for them (4.5).
     *
     * @param reader null for nobody signed in
     */
    public Withdrawal read(final Account reader, final Work work) {
        if (reader == null) {
            return null;
        }
        return (Withdrawal) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Submission submission = Submissions.ofWork(session,
                                                           work.getWorkNo());
                if (submission == null
                        || (submission.getPersonNo() != reader.getPersonNo()
                            && !Reviews.mayAsk(session, reader, work))) {
                    return null;
                }
                Withdrawal withdrawal = ofWork(session, work.getWorkNo());
                if (withdrawal != null) {
                    withdrawal.setWords(Assertions.text(session,
                            withdrawal.getAssertionNo()));
                }
                return withdrawal;
            }
        });
    }

    // Within a transaction of the caller's.

    /** The withdrawal of a work, without its words; null if none. */
    static Withdrawal ofWork(DatabaseSession session, int workNo) {
        Withdrawal asked = new Withdrawal();
        asked.setWorkNo(workNo);
        Withdrawal withdrawal = (Withdrawal) session.queryOne(
                "withdrawal.ofWork", asked, Withdrawal.class);
        if (withdrawal == null) {
            return null;
        }
        Withdrawal release = (Withdrawal) session.queryOne("release.ofWork",
                asked, Withdrawal.class);
        if (release != null) {
            withdrawal.setReleasedBy(release.getReleasedBy());
            withdrawal.setReleasedAs(release.getReleasedAs());
            withdrawal.setReleasedAt(release.getReleasedAt());
        }
        return withdrawal;
    }

    private static String state(DatabaseSession session, int workNo) {
        Decision asked = new Decision();
        asked.setWorkNo(workNo);
        return ((Work) session.queryOne("decision.state", asked,
                                        Work.class)).getState();
    }

    private static String occasion(DatabaseSession session, Account account,
                                   int workNo) {
        Submission submission = Submissions.ofWork(session, workNo);
        if (submission == null
                || submission.getPersonNo() != account.getPersonNo()) {
            return null;
        }
        String state = state(session, workNo);
        if (Work.SUBMITTED.equals(state)
                || Work.AWAITING_REVISION.equals(state)
                || Work.REVISED.equals(state)
                || Work.ACCEPTED.equals(state)) {
            return WITHDRAW;
        }
        // Once (3.2).
        return Work.PASSED.equals(state) && ofWork(session, workNo) == null
               ? ASK : null;
    }

    private static boolean mayRelease(DatabaseSession session,
                                      Account account, Work work) {
        return Work.PASSED.equals(state(session, work.getWorkNo()))
               && ofWork(session, work.getWorkNo()) != null
               && Reviews.mayAsk(session, account, work);
    }

    private static Person person(DatabaseSession session, Account account) {
        Person asked = new Person();
        asked.setPersonNo(account.getPersonNo());
        return (Person) session.queryOne("person.byNumber", asked,
                                         Person.class);
    }

    /** A letter of that kind to each editor of the work. */
    private void toEditors(DatabaseSession session, String message,
                           Submission submission, Person author) {
        List editors = Journals.editors(session, submission.getJournalNo());
        for (int i = 0; i < editors.size(); i++) {
            Editor editor = (Editor) editors.get(i);
            // Not an editor of their own paper (REVIEW-1, 3.1).
            if (editor.getPersonNo() == submission.getPersonNo()) {
                continue;
            }
            Map letter = about(message, submission);
            letter.put("to", editor.getAddress());
            letter.put("name", editor.getName());
            letter.put("author", author.getName());
            queue(session, letter);
        }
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
