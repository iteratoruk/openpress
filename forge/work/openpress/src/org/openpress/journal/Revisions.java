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
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Revised papers and the replies sent with them (note REVISE-1,
 * whose sections these are).  (com.iterator.sql.Work, a
 * transaction's piece of work, is written in full here: Work is the
 * paper.)
 *
 * <pre>
 *     String occasion = revisions.occasion(author, work);
 *     if (occasion != null
 *             &amp;&amp; revisions.objections(occasion, reply).isEmpty()) {
 *         revisions.revise(author, work, manuscript, reply);
 *     }
 * </pre>
 */
public class Revisions {

    /** The occasion of a paper that answers a decision (2). */
    public static final String DECISION = "decision";

    /** The occasion of a paper that mends a proof (2). */
    public static final String PROOF = "proof";

    /** The occasion of the final copy of an accepted paper (PRESS-1, 2). */
    public static final String FINAL = "final";

    private static final int LONGEST_REPLY = 10000;

    private Database database;
    private Works works;
    private JobQueue mail = new JobQueue("mail");

    public Revisions(Database database, Works works) {
        this.database = database;
        this.works = works;
    }

    /**
     * The statements this needs, for the mapper of its database,
     * which must have those of the decisions too.
     */
    public static StatementFile statements() {
        return Tables.file(Revisions.class, "revisions.sql");
    }

    /**
     * On what occasion a revised paper would now be taken from the
     * holder of the account: DECISION, PROOF, FINAL, or null if none
     * would be (3; PRESS-1, 3.1).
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
     * What is wrong with a reply as it was typed, for that occasion:
     * words for the author under "reply".  Empty when all is in
     * order (4.4).
     */
    public Map objections(String occasion, String reply) {
        Map objections = new HashMap();
        if (!DECISION.equals(occasion)) {
            return objections;
        }
        int length = Reviews.kept(reply).length();
        if (length == 0) {
            objections.put("reply", "Please tell the editors here what you"
                                    + " have changed.");
        } else if (length > LONGEST_REPLY) {
            objections.put("reply", "That is too long for us: "
                    + LONGEST_REPLY + " characters is the most, and this is "
                    + length + ".");
        }
        return objections;
    }

    /**
     * Takes a revised paper from the holder of the account: stores
     * the manuscript as the next revision of the work, and the reply
     * with it when it answers a decision; has the revision typeset;
     * and queues the letters (5).
     *
     * @param reply the author's words to the editors; not looked at
     *        when a proof is mended
     * @return the work as it then is; null, with nothing stored, if
     *         no revised paper would be taken from them now
     * @exception IllegalArgumentException if the reply or the
     *            manuscript is not in order
     */
    public Work revise(final Account author, final Work work,
                       final Manuscript manuscript, final String reply) {
        if (author == null) {
            return null;
        }
        return (Work) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                // Of two sent at once the second waits here, and then
                // finds that none would be taken (5.2).
                Work held = Works.lock(session, work.getHandle());
                String occasion = held == null ? null
                        : occasion(session, author, held.getWorkNo());
                if (occasion == null) {
                    return null;
                }
                Map objections = objections(occasion, reply);
                if (!objections.isEmpty()) {
                    throw new IllegalArgumentException(
                            "the reply is not in order: " + objections);
                }
                boolean answering = DECISION.equals(occasion);
                Work revised = works.revise(session, held, manuscript,
                        answering ? Work.REVISED : held.getState(),
                        new Integer(author.getPersonNo()));
                int revisionNo = revised.getRevisions().size();
                Person asked = new Person();
                asked.setPersonNo(author.getPersonNo());
                Person person = (Person) session.queryOne("person.byNumber",
                        asked, Person.class);
                Integer replyNo = null;
                if (answering) {
                    Decision of = new Decision();
                    of.setWorkNo(held.getWorkNo());
                    List decisions = session.query("decision.ofWork", of,
                                                   Decision.class);
                    Assertion assertion = new Assertion();
                    assertion.setKind(Assertion.REPLY);
                    assertion.setWorkNo(held.getWorkNo());
                    assertion.setRevisionNo(revisionNo);
                    assertion.setPersonNo(author.getPersonNo());
                    assertion.setSignedAs(person.getName());
                    assertion.setBody(Reviews.kept(reply));
                    assertion = Assertions.store(session, assertion);
                    Reply stored = new Reply();
                    stored.setAssertionNo(assertion.getAssertionNo());
                    // The work awaits revision because of the last.
                    stored.setDecisionNo(((Decision) decisions.get(
                            decisions.size() - 1)).getAssertionNo());
                    session.update("reply.insert", stored);
                    replyNo = new Integer(assertion.getAssertionNo());
                }
                // A proof of it (TYPESET-1, 3.1).
                Typesettings.queue(session, held.getHandle(), revisionNo);

                // The submission as it now is, with the new title.
                Submission submission = Submissions.ofWork(session,
                                                           held.getWorkNo());
                Map received = letter("revision-received", submission,
                                      revisionNo, occasion);
                received.put("to", author.getAddress());
                received.put("name", person.getName());
                queue(session, received);
                List editors = Journals.editors(session,
                                                submission.getJournalNo());
                for (int i = 0; i < editors.size(); i++) {
                    Editor editor = (Editor) editors.get(i);
                    // Not an editor of their own paper (REVIEW-1, 3.1).
                    if (editor.getPersonNo() == submission.getPersonNo()) {
                        continue;
                    }
                    Map arrived = letter("revision-arrived", submission,
                                         revisionNo, occasion);
                    arrived.put("to", editor.getAddress());
                    arrived.put("name", editor.getName());
                    arrived.put("submitter", person.getName());
                    if (replyNo != null) {
                        arrived.put("reply", replyNo);
                    }
                    queue(session, arrived);
                }
                return revised;
            }
        });
    }

    /**
     * The reply of that number of the work, with its words, if the
     * holder of the account may read it: the editors of the work and
     * the person who sent it (7.2).
     *
     * @param reader null for nobody signed in
     * @return null if there is none for them
     */
    public Reply read(final Account reader, final Work work,
                      final int assertionNo) {
        if (reader == null) {
            return null;
        }
        return (Reply) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Reply asked = new Reply();
                asked.setWorkNo(work.getWorkNo());
                List replies = session.query("reply.ofWork", asked,
                                             Reply.class);
                for (int i = 0; i < replies.size(); i++) {
                    Reply reply = (Reply) replies.get(i);
                    if (reply.getAssertionNo() != assertionNo) {
                        continue;
                    }
                    if (reply.getPersonNo() != reader.getPersonNo()
                            && !Reviews.mayAsk(session, reader, work)) {
                        return null;
                    }
                    reply.setWords(Assertions.text(session, assertionNo));
                    return reply;
                }
                return null;
            }
        });
    }

    /**
     * The replies of a work, the earliest first, without their words
     * (7.4).
     */
    public List ofWork(int workNo) {
        final Reply asked = new Reply();
        asked.setWorkNo(workNo);
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return session.query("reply.ofWork", asked, Reply.class);
            }
        });
    }

    // Within a transaction of the caller's.

    private static String occasion(DatabaseSession session, Account account,
                                   int workNo) {
        Submission submission = Submissions.ofWork(session, workNo);
        if (submission == null
                || submission.getPersonNo() != account.getPersonNo()) {
            return null;
        }
        Decision asked = new Decision();
        asked.setWorkNo(workNo);
        String state = ((Work) session.queryOne("decision.state", asked,
                                                Work.class)).getState();
        if (Work.AWAITING_REVISION.equals(state)) {
            return DECISION;
        }
        if (Work.ACCEPTED.equals(state)) {
            // Until it is passed for press (PRESS-1, 3.1).
            return FINAL;
        }
        if (Decisions.finished(state)) {
            return null;
        }
        int latest = ((Decision) session.queryOne("decision.latestRevision",
                asked, Decision.class)).getRevisionNo();
        Typesetting typesetting = Typesettings.latest(session, workNo,
                                                      latest);
        return typesetting != null
               && Typesetting.FAILED.equals(typesetting.getOutcome())
               ? PROOF : null;
    }

    private static Map letter(String message, Submission submission,
                              int revisionNo, String occasion) {
        Map letter = new HashMap();
        letter.put("message", message);
        letter.put("journal", submission.getJournalTitle());
        letter.put("title", submission.getTitle());
        letter.put("handle", submission.getHandle());
        letter.put("revision", new Integer(revisionNo));
        letter.put("occasion", occasion);
        return letter;
    }

    private void queue(DatabaseSession session, Map letter) {
        Job job = new Job();
        job.writeBody(letter);
        mail.put(session, job);
    }
}
