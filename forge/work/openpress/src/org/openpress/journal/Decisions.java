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
 * The editors' decisions on papers (note DECISION-1, whose sections
 * these are).  (com.iterator.sql.Work, a transaction's piece of work,
 * is written in full here: Work is the paper.)
 *
 * <pre>
 *     if (decisions.isOpen(work)
 *             &amp;&amp; decisions.objections(decision, words).isEmpty()) {
 *         decisions.decide(editor, work, decision, words);  // letters
 *     }
 * </pre>
 */
public class Decisions {

    private static final int LONGEST_WORDS = 10000;

    private Database database;
    private JobQueue mail = new JobQueue("mail");

    public Decisions(Database database) {
        this.database = database;
    }

    /** The statements this needs, for the mapper of its database. */
    public static StatementFile statements() {
        return Tables.file(Decisions.class, "decisions.sql");
    }

    /**
     * Whether a decision can be made on the work: its latest revision
     * has none, and it has been neither accepted nor rejected (2).
     */
    public boolean isOpen(final Work work) {
        Boolean open = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(isOpen(session, work.getWorkNo()));
            }
        });
        return open.booleanValue();
    }

    /**
     * What is wrong with a decision as it was typed: words for the
     * editor under "decision" and "words".  Empty when all is in
     * order (4.1).
     */
    public Map objections(String decision, String words) {
        Map objections = new HashMap();
        if (!Decision.ACCEPT.equals(decision)
                && !Decision.REVISE.equals(decision)
                && !Decision.REJECT.equals(decision)) {
            objections.put("decision", "Please say which of the three you"
                                       + " have decided.");
        }
        int length = Reviews.kept(words).length();
        if (length == 0) {
            objections.put("words", "Please write to the author here.");
        } else if (length > LONGEST_WORDS) {
            objections.put("words", "That is too long for us: "
                    + LONGEST_WORDS + " characters is the most, and this is "
                    + length + ".");
        }
        return objections;
    }

    /**
     * Signs a decision on the latest revision of the work as the
     * holder of the account: stores it as an assertion, brings the
     * history and state of the work up to date, and queues the
     * letters to the author and to those asked to review (5).
     *
     * @return the decision as it is kept; null, with nothing stored,
     *         if the work is not open or the account is not that of
     *         one of its editors
     * @exception IllegalArgumentException if objections(...) is not
     *            empty
     */
    public Decision decide(final Account editor, final Work work,
                           final String decision, String words) {
        Map objections = objections(decision, words);
        if (!objections.isEmpty()) {
            throw new IllegalArgumentException(
                    "the decision is not in order: " + objections);
        }
        if (editor == null) {
            return null;
        }
        final String kept = Reviews.kept(words);
        return (Decision) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                // Of two editors deciding at once the second waits
                // here, and then finds the work no longer open (5.3).
                Work held = Works.lock(session, work.getHandle());
                if (held == null || !Reviews.mayAsk(session, editor, work)
                        || !isOpen(session, held.getWorkNo())) {
                    return null;
                }
                Decision made = new Decision();
                made.setWorkNo(held.getWorkNo());
                made.setDecision(decision);
                made.setRevisionNo(((Decision) session.queryOne(
                        "decision.latestRevision", made,
                        Decision.class)).getRevisionNo());
                // As things stand before this decision is among them.
                int since = last(session.query("decision.ofWork", made,
                                               Decision.class));
                List requests = Reviews.ofWork(session, held.getWorkNo());

                Person asked = new Person();
                asked.setPersonNo(editor.getPersonNo());
                Person person = (Person) session.queryOne("person.byNumber",
                        asked, Person.class);
                Assertion assertion = new Assertion();
                assertion.setKind(Assertion.DECISION);
                assertion.setWorkNo(held.getWorkNo());
                assertion.setRevisionNo(made.getRevisionNo());
                assertion.setPersonNo(editor.getPersonNo());
                assertion.setSignedAs(person.getName());
                assertion.setBody(kept);
                assertion = Assertions.store(session, assertion);
                made.setAssertionNo(assertion.getAssertionNo());
                // Every request made of the work until now is closed
                // by this (6.1).  Whoever asks holds the work as we
                // do, so none is being made meanwhile.
                Integer last = ((Decision) session.queryOne(
                        "decision.lastRequest", null,
                        Decision.class)).getLastRequestNo();
                made.setLastRequestNo(last == null ? new Integer(0) : last);
                session.update("decision.insert", made);
                Works.record(session, held, event(decision), state(decision),
                             editor.getPersonNo());

                Submission submission = Submissions.ofWork(session,
                                                           held.getWorkNo());
                Account author = (Account) session.queryOne(
                        "decision.author", made, Account.class);
                Map letter = about("decision-made", submission);
                letter.put("to", author.getAddress());
                letter.put("name", submission.getSubmitter());
                letter.put("handle", submission.getHandle());
                letter.put("decision", decision);
                letter.put("editor", person.getName());
                letter.put("number", new Integer(made.getAssertionNo()));
                queue(session, letter);
                for (int i = 0; i < requests.size(); i++) {
                    ReviewRequest request = (ReviewRequest) requests.get(i);
                    Review review = request.getReview();
                    String standing = request.getStanding();
                    if (review != null
                            && review.getAssertionNo() > since) {
                        letter = about("decision-reviewer", submission);
                        letter.put("decision", decision);
                    } else if (review == null && !request.isClosed()
                            && (ReviewRequest.AGREED.equals(standing)
                                || ReviewRequest.ASKED.equals(standing))) {
                        letter = about("review-not-needed", submission);
                    } else {
                        continue;
                    }
                    // At the address at which they were asked (5.6).
                    letter.put("to", request.getAddress());
                    letter.put("name", request.getName());
                    queue(session, letter);
                }
                return numbered(session, held.getWorkNo(),
                                made.getAssertionNo());
            }
        });
    }

    /**
     * Whether the holder of the account is shown the decisions of the
     * work: the person who submitted it, and its editors (7.2).
     *
     * @param reader null for nobody signed in
     */
    public boolean mayRead(final Account reader, final Work work) {
        if (reader == null) {
            return false;
        }
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(mayRead(session, reader, work));
            }
        });
        return may.booleanValue();
    }

    /**
     * The decision of that number of the work, with the editor's
     * words and the reports that go with it, if the holder of the
     * account may read it (7.2, 7.3).
     *
     * @param reader null for nobody signed in
     * @return null if there is none for them
     */
    public Decision read(final Account reader, final Work work,
                         final int assertionNo) {
        if (reader == null) {
            return null;
        }
        return (Decision) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                if (!mayRead(session, reader, work)) {
                    return null;
                }
                return numbered(session, work.getWorkNo(), assertionNo);
            }
        });
    }

    /**
     * The decisions of a work, the earliest first, without their
     * words or reports (7.4).
     */
    public List ofWork(int workNo) {
        final Decision asked = new Decision();
        asked.setWorkNo(workNo);
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return session.query("decision.ofWork", asked,
                                     Decision.class);
            }
        });
    }

    // Within a transaction of the caller's.

    /**
     * Whether the editors have finished with a work in that state:
     * it has been accepted or rejected, whatever has followed
     * (PRESS-1, 3.3), or its author has withdrawn it (WITHDRAW-1,
     * 7.1).
     */
    static boolean finished(String state) {
        return Work.ACCEPTED.equals(state) || Work.REJECTED.equals(state)
               || Work.PASSED.equals(state) || Work.PUBLISHED.equals(state)
               || Work.WITHDRAWN.equals(state);
    }

    static boolean isOpen(DatabaseSession session, int workNo) {
        Decision asked = new Decision();
        asked.setWorkNo(workNo);
        Work work = (Work) session.queryOne("decision.state", asked,
                                            Work.class);
        if (work == null || finished(work.getState())) {
            return false;
        }
        Decision latest = (Decision) session.queryOne("decision.ofLatest",
                asked, Decision.class);
        return latest.getDecided() == 0;
    }

    private static boolean mayRead(DatabaseSession session, Account reader,
                                   Work work) {
        Submission submission = Submissions.ofWork(session, work.getWorkNo());
        return submission != null
               && (submission.getPersonNo() == reader.getPersonNo()
                   || Reviews.mayAsk(session, reader, work));
    }

    /**
     * The decision of that number of the work, or null, with its
     * words and with the report of each review of the work returned
     * after the decision before it and before itself (7.3).
     * Assertions are numbered in the order in which they are signed.
     */
    static Decision numbered(DatabaseSession session, int workNo,
                             int assertionNo) {
        Decision asked = new Decision();
        asked.setWorkNo(workNo);
        List decisions = session.query("decision.ofWork", asked,
                                       Decision.class);
        Decision found = null;
        int since = 0;
        for (int i = 0; i < decisions.size() && found == null; i++) {
            Decision decision = (Decision) decisions.get(i);
            if (decision.getAssertionNo() == assertionNo) {
                found = decision;
            } else {
                since = decision.getAssertionNo();
            }
        }
        if (found == null) {
            return null;
        }
        found.setWords(Assertions.text(session, assertionNo));
        Review of = new Review();
        of.setWorkNo(workNo);
        List reviews = session.query("review.ofWork", of, Review.class);
        List reports = new ArrayList();
        for (int i = 0; i < reviews.size(); i++) {
            int number = ((Review) reviews.get(i)).getAssertionNo();
            if (number > since && number < assertionNo) {
                reports.add(Assertions.text(session, number));
            }
        }
        found.setReports(reports);
        return found;
    }

    /** The number of the last of some decisions; 0 if there are none. */
    private static int last(List decisions) {
        return decisions.isEmpty() ? 0
                : ((Decision) decisions.get(decisions.size() - 1))
                        .getAssertionNo();
    }

    private static String event(String decision) {
        return Decision.ACCEPT.equals(decision) ? WorkEvent.ACCEPTED
             : Decision.REVISE.equals(decision) ? WorkEvent.REVISION_ASKED
             : WorkEvent.REJECTED;
    }

    private static String state(String decision) {
        return Decision.ACCEPT.equals(decision) ? Work.ACCEPTED
             : Decision.REVISE.equals(decision) ? Work.AWAITING_REVISION
             : Work.REJECTED;
    }

    /** The beginning of a letter about a work. */
    private static Map about(String message, Submission submission) {
        Map letter = new HashMap();
        letter.put("message", message);
        letter.put("journal", submission.getJournalTitle());
        letter.put("title", submission.getTitle());
        return letter;
    }

    private void queue(DatabaseSession session, Map letter) {
        Job job = new Job();
        job.writeBody(letter);
        mail.put(session, job);
    }
}
