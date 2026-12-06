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

import com.iterator.commons.StringUtil;
import com.iterator.commons.secret.Secret;
import com.iterator.queue.Job;
import com.iterator.queue.JobQueue;
import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.StatementFile;

import org.openpress.Tables;
import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.account.Person;
import org.openpress.work.BylineEntry;
import org.openpress.work.Revision;
import org.openpress.work.Work;

/**
 * Asking people to review a paper, and their answers (note
 * REVIEW-1).  (com.iterator.sql.Work, a transaction's piece of work,
 * is written in full here: Work is the paper.)
 *
 * <pre>
 *     if (reviews.mayAsk(editor, work)
 *             &amp;&amp; reviews.objections(work, name, address).isEmpty()) {
 *         reviews.ask(editor, work, name, address);    // a letter
 *     }
 *     ...
 *     if (reviews.usable(token, account) != null) {
 *         reviews.answer(token, account, true);
 *     }
 * </pre>
 */
public class Reviews {

    private static final int LONGEST_NAME = 200;

    /** The width of a letter (LETTER-1, 4.5). */
    private static final int WIDTH = 72;

    private Database database;
    private int secondsToAnswer;
    private JobQueue mail = new JobQueue("mail");

    /**
     * @param secondsToAnswer how long a request may be answered
     */
    public Reviews(Database database, int secondsToAnswer) {
        this.database = database;
        this.secondsToAnswer = secondsToAnswer;
    }

    /** The statements this needs, for the mapper of its database. */
    public static StatementFile statements() {
        return Tables.file(Reviews.class, "reviews.sql");
    }

    /**
     * Whether the holder of the account is one of the editors of the
     * work: an editor of the journal it was submitted to who did not
     * submit it (3.1).  Only they ask for reviews of it and see who
     * was asked.
     *
     * @param account null for nobody signed in
     */
    public boolean mayAsk(final Account account, final Work work) {
        if (account == null) {
            return false;
        }
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(mayAsk(session, account, work));
            }
        });
        return may.booleanValue();
    }

    /**
     * What is wrong with a name and address at which to ask for a
     * review of the work: words for the editor under "name" and
     * "address".  Empty when all is in order (3.4, 3.5).
     */
    public Map objections(final Work work, String name, String address) {
        final Map objections = new HashMap();
        String named = name == null ? "" : name.trim();
        if (named.length() == 0) {
            objections.put("name", "Please give the name of the person"
                                   + " to be asked.");
        } else if (named.length() > LONGEST_NAME) {
            objections.put("name", "That is too long for us: "
                    + LONGEST_NAME + " characters is the most.");
        }
        final String key = Accounts.key(address);
        if (key.length() == 0) {
            objections.put("address", "Please give the mail address at"
                                      + " which to ask them.");
        } else if (!Accounts.isAddress(key)) {
            objections.put("address", "That is not a mail address as we"
                    + " know them: we expect something like"
                    + " name@university.ac.uk.");
        } else {
            database.transact(new com.iterator.sql.Work() {
                public Object run(DatabaseSession session) {
                    String words = addressObjection(session, work, key);
                    if (words != null) {
                        objections.put("address", words);
                    }
                    return null;
                }
            });
        }
        return objections;
    }

    /**
     * Stores a request to the person of that name at that address to
     * review the work, and queues the letter that carries its token
     * (3.6, 4).
     *
     * @return the request
     * @exception IllegalArgumentException if the editor is not one of
     *            the editors of the work, or objections(...) is not
     *            empty
     */
    public ReviewRequest ask(final Account editor, final Work work,
                             final String name, final String address) {
        Map objections = objections(work, name, address);
        if (!objections.isEmpty()) {
            throw new IllegalArgumentException(
                    "the request is not in order: " + objections);
        }
        final String token = Secret.next();
        final ReviewRequest request = new ReviewRequest();
        request.setWorkNo(work.getWorkNo());
        request.setAskedBy(editor.getPersonNo());
        request.setName(name.trim());
        request.setAddress(address.trim());
        request.setAddressKey(Accounts.key(address));
        request.setTokenDigest(Secret.sha1(token));
        request.setLifetime(secondsToAnswer + " seconds");
        return (ReviewRequest) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                if (!mayAsk(session, editor, work)) {
                    throw new IllegalArgumentException(editor.getAddress()
                            + " is not one of the editors of "
                            + work.getHandle());
                }
                // Asked by somebody else since we looked.
                String words = addressObjection(session, work,
                                                request.getAddressKey());
                if (words != null) {
                    throw new IllegalArgumentException(words);
                }
                session.update("request.insert", request);
                ReviewRequest stored = byDigest(session, request);
                Submission submission = Submissions.ofWork(session,
                                                           work.getWorkNo());
                Revision latest = latest(work);
                Map letter = new HashMap();
                letter.put("message", "review-asked");
                letter.put("to", stored.getAddress());
                letter.put("name", stored.getName());
                letter.put("editor", stored.getAskerName());
                letter.put("journal", submission.getJournalTitle());
                letter.put("title", latest.getTitle());
                letter.put("authors", authors(latest));
                if (latest.getAbstract() != null) {
                    letter.put("abstract",
                               StringUtil.fold(latest.getAbstract(), WIDTH));
                }
                letter.put("token", token);
                letter.put("days", new Integer(secondsToAnswer / 86400));
                queue(session, letter);
                return stored;
            }
        });
    }

    /** The requests of a work, the earliest first (3.3). */
    public List ofWork(int workNo) {
        final ReviewRequest asked = new ReviewRequest();
        asked.setWorkNo(workNo);
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return session.query("request.ofWork", asked,
                                     ReviewRequest.class);
            }
        });
    }

    /**
     * The request whose token this is, if the holder of the account
     * can still answer it: unanswered, within its time, and the work
     * not one they submitted (5.1, 5.3).
     *
     * @param account null to ask of nobody in particular
     * @return null if it cannot be used
     */
    public ReviewRequest usable(final String token, final Account account) {
        if (token == null) {
            return null;
        }
        return (ReviewRequest) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return usable(session, token, account);
            }
        });
    }

    /**
     * Records the answer of the holder of the account to the request
     * whose token this is, and queues the letter that tells the
     * editor who asked (5.5, 5.6).  Whoever agrees is from then a
     * reviewer of the work.
     *
     * @return the request as answered; null if it could not be
     *         used, or no longer
     */
    public ReviewRequest answer(final String token, final Account account,
                                final boolean agree) {
        if (token == null || account == null) {
            return null;
        }
        return (ReviewRequest) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                ReviewRequest request = usable(session, token, account);
                if (request == null) {
                    return null;
                }
                Person asked = new Person();
                asked.setPersonNo(account.getPersonNo());
                Person person = (Person) session.queryOne("person.byNumber",
                        asked, Person.class);
                request.setAnswer(agree ? ReviewRequest.AGREED
                                        : ReviewRequest.DECLINED);
                request.setPersonNo(new Integer(account.getPersonNo()));
                request.setAnsweredAs(person.getName());
                if (session.update("request.answer", request) != 1) {
                    // Somebody answered it between our asking and now.
                    return null;
                }
                Map letter = new HashMap();
                letter.put("message", "review-" + request.getAnswer());
                letter.put("to", request.getAskerAddress());
                letter.put("name", request.getAskerName());
                letter.put("asked", request.getName());
                letter.put("reviewer", person.getName());
                letter.put("title", Submissions.ofWork(session,
                        request.getWorkNo()).getTitle());
                letter.put("handle", request.getHandle());
                queue(session, letter);
                request.setTokenDigest(Secret.sha1(token));
                return byDigest(session, request);
            }
        });
    }

    /**
     * What a person has agreed to review, the latest agreed first,
     * each with the handle and title of its work and its journal
     * (6.2).
     */
    public List ofReviewer(int personNo) {
        final ReviewRequest asked = new ReviewRequest();
        asked.setPersonNo(new Integer(personNo));
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return session.query("request.ofReviewer", asked,
                                     ReviewRequest.class);
            }
        });
    }

    // Within a transaction of the caller's.

    /** Whether the person has agreed to review the work, for Submissions. */
    static boolean isReviewer(DatabaseSession session, int workNo,
                              int personNo) {
        ReviewRequest asked = new ReviewRequest();
        asked.setWorkNo(workNo);
        asked.setPersonNo(new Integer(personNo));
        ReviewRequest found = (ReviewRequest) session.queryOne(
                "request.reviewer", asked, ReviewRequest.class);
        return found.getAsked() > 0;
    }

    private static boolean mayAsk(DatabaseSession session, Account account,
                                  Work work) {
        Submission submission = Submissions.ofWork(session, work.getWorkNo());
        if (submission == null
                || submission.getPersonNo() == account.getPersonNo()) {
            return false;
        }
        Editor asked = new Editor();
        asked.setJournalNo(submission.getJournalNo());
        asked.setPersonNo(account.getPersonNo());
        return session.queryOne("editor.one", asked, Editor.class) != null;
    }

    /** Why nobody is to be asked at that address, or null (3.5). */
    private static String addressObjection(DatabaseSession session,
                                           Work work, String key) {
        Submission submission = Submissions.ofWork(session, work.getWorkNo());
        Editor asked = new Editor();
        asked.setAddress(key);
        Editor holder = (Editor) session.queryOne("editor.account", asked,
                                                  Editor.class);
        if (submission != null && holder != null
                && holder.getPersonNo() == submission.getPersonNo()) {
            return "That is the address of the person who submitted the"
                   + " paper, who cannot review it.";
        }
        ReviewRequest alike = new ReviewRequest();
        alike.setWorkNo(work.getWorkNo());
        alike.setAddressKey(key);
        ReviewRequest found = (ReviewRequest) session.queryOne(
                "request.standing", alike, ReviewRequest.class);
        if (found.getAsked() > 0) {
            return "Somebody at that address has been asked already, and"
                   + " has agreed or has still to answer.";
        }
        return null;
    }

    private static ReviewRequest usable(DatabaseSession session, String token,
                                        Account account) {
        ReviewRequest shown = new ReviewRequest();
        shown.setTokenDigest(Secret.sha1(token));
        ReviewRequest request = byDigest(session, shown);
        if (request == null
                || !ReviewRequest.ASKED.equals(request.getStanding())) {
            return null;
        }
        if (account != null) {
            Submission submission = Submissions.ofWork(session,
                                                       request.getWorkNo());
            if (submission.getPersonNo() == account.getPersonNo()) {
                return null;
            }
        }
        return request;
    }

    private static ReviewRequest byDigest(DatabaseSession session,
                                          ReviewRequest shown) {
        return (ReviewRequest) session.queryOne("request.byDigest", shown,
                                                ReviewRequest.class);
    }

    private static Revision latest(Work work) {
        List revisions = work.getRevisions();
        return (Revision) revisions.get(revisions.size() - 1);
    }

    /** The names of a byline as a letter gives them: "A, B and C". */
    private static String authors(Revision revision) {
        List byline = revision.getByline();
        StringBuffer authors = new StringBuffer();
        for (int i = 0; i < byline.size(); i++) {
            if (i > 0) {
                authors.append(i == byline.size() - 1 ? " and " : ", ");
            }
            authors.append(((BylineEntry) byline.get(i)).getName());
        }
        return authors.toString();
    }

    private void queue(DatabaseSession session, Map letter) {
        Job job = new Job();
        job.writeBody(letter);
        mail.put(session, job);
    }
}
