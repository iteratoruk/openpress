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
import org.openpress.assertion.Assertion;
import org.openpress.assertion.Assertions;
import org.openpress.work.BylineEntry;
import org.openpress.work.Revision;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Asking people to review a paper, their answers (note REVIEW-1),
 * and the reviews they return (note REVIEW-2).  (com.iterator.sql.Work, a transaction's piece of work,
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

    private static final String NOT_OPEN =
        "A decision has been made on this paper, so nobody can be asked"
        + " to review it now.";

    /** The most characters of a report and of a note (REVIEW-2, 4.1). */
    private static final int LONGEST_REPORT = 40000;
    private static final int LONGEST_NOTE = 2000;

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
     * "address", and under "form" that nobody can be asked at all
     * (DECISION-1, 6.2).  Empty when all is in order (3.4, 3.5).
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
        }
        final boolean addressed = !objections.containsKey("address");
        database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                if (!Decisions.isOpen(session, work.getWorkNo())) {
                    objections.put("form", NOT_OPEN);
                } else if (addressed) {
                    String words = addressObjection(session, work, key);
                    if (words != null) {
                        objections.put("address", words);
                    }
                }
                return null;
            }
        });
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
                // Held, so that a decision is made wholly before this
                // request or wholly after it (DECISION-1, 6.1).
                Works.lock(session, work.getHandle());
                if (!Decisions.isOpen(session, work.getWorkNo())) {
                    throw new IllegalArgumentException(NOT_OPEN);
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
                // What is being asked this time (ROUND-1, 4): which
                // revision, whether there has been a decision on the
                // paper, and whether a review has come from this
                // address before.
                Decision of = new Decision();
                of.setWorkNo(work.getWorkNo());
                letter.put("revision", new Integer(latest.getRevisionNo()));
                letter.put("revised", session.query("decision.ofWork", of,
                        Decision.class).isEmpty() ? "no" : "yes");
                ReviewRequest alike = new ReviewRequest();
                alike.setWorkNo(work.getWorkNo());
                alike.setAddressKey(request.getAddressKey());
                letter.put("returning", ((ReviewRequest) session.queryOne(
                        "request.reviewed", alike, ReviewRequest.class))
                        .getAsked() > 0 ? "yes" : "no");
                queue(session, letter);
                return stored;
            }
        });
    }

    /**
     * The requests of a work, the earliest first (3.3), each with the
     * review that answers it, without its report, once there is one
     * (REVIEW-2, 6.4), and marked if a decision has closed it
     * (DECISION-1, 6.1).
     */
    public List ofWork(final int workNo) {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return ofWork(session, workNo);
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
                // A work reviewed twice is listed once, by the
                // request agreed to last.
                List agreed = session.query("request.ofReviewer", asked,
                                            ReviewRequest.class);
                List works = new ArrayList();
                List listed = new ArrayList();
                for (int i = 0; i < agreed.size(); i++) {
                    ReviewRequest request = (ReviewRequest) agreed.get(i);
                    Integer workNo = new Integer(request.getWorkNo());
                    if (!works.contains(workNo)) {
                        works.add(workNo);
                        listed.add(request);
                    }
                }
                return listed;
            }
        });
    }

    // Asking again (note ROUND-1, 3).

    /**
     * The earlier reviewers of a work who may be asked again: for
     * each address at which somebody returned a review in a round
     * that a decision has ended, the last such request, with its
     * review, unless somebody at that address is asked at present.
     * Empty while the work is not open (3.2).
     */
    public List askable(final Work work) {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                List askable = new ArrayList();
                if (!Decisions.isOpen(session, work.getWorkNo())) {
                    return askable;
                }
                List keys = new ArrayList();
                List requests = ofWork(session, work.getWorkNo());
                for (int i = 0; i < requests.size(); i++) {
                    ReviewRequest request = (ReviewRequest) requests.get(i);
                    if (!request.isClosed() || request.getReview() == null) {
                        continue;
                    }
                    String key = Accounts.key(request.getAddress());
                    int before = keys.indexOf(key);
                    if (before >= 0) {
                        keys.remove(before);
                        askable.remove(before);
                    }
                    ReviewRequest alike = new ReviewRequest();
                    alike.setWorkNo(work.getWorkNo());
                    alike.setAddressKey(key);
                    ReviewRequest standing = (ReviewRequest) session.queryOne(
                            "request.standing", alike, ReviewRequest.class);
                    if (standing.getAsked() == 0) {
                        keys.add(key);
                        askable.add(request);
                    }
                }
                return askable;
            }
        });
    }

    /**
     * Asks an earlier reviewer again, at the name and address of
     * that request, as ask(...) does (3.2, 3.3).
     *
     * @param requestNo the number of one of askable(work)
     * @exception IllegalArgumentException if it is none of them, or
     *            for what ask(...) refuses
     */
    public ReviewRequest askAgain(Account editor, Work work,
                                  int requestNo) {
        List askable = askable(work);
        for (int i = 0; i < askable.size(); i++) {
            ReviewRequest earlier = (ReviewRequest) askable.get(i);
            if (earlier.getRequestNo() == requestNo) {
                return ask(editor, work, earlier.getName(),
                           earlier.getAddress());
            }
        }
        throw new IllegalArgumentException("request " + requestNo
                + " is not one by which somebody can be asked again to"
                + " review " + work.getHandle());
    }

    // Reviews returned (note REVIEW-2, whose sections these are).

    /**
     * The request of which a review is awaited of the holder of the
     * account for the work: one they agreed to that no review
     * answers, the earliest if there are several (3.1).
     *
     * @param account null for nobody signed in
     * @return null if none is awaited of them
     */
    public ReviewRequest awaited(final Account account, final Work work) {
        if (account == null) {
            return null;
        }
        return (ReviewRequest) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return awaited(session, account, work);
            }
        });
    }

    /**
     * What is wrong with a review as it was typed: words for the
     * reviewer under "recommendation", "report" and "note".  Empty
     * when all is in order (4.1).
     */
    public Map reviewObjections(String recommendation, String report,
                                String note) {
        Map objections = new HashMap();
        if (!Review.ACCEPT.equals(recommendation)
                && !Review.REVISE.equals(recommendation)
                && !Review.REJECT.equals(recommendation)) {
            objections.put("recommendation", "Please say which of the"
                                             + " three you recommend.");
        }
        int length = kept(report).length();
        if (length == 0) {
            objections.put("report", "Please write your report here.");
        } else if (length > LONGEST_REPORT) {
            objections.put("report", tooLong(LONGEST_REPORT, length));
        }
        length = kept(note).length();
        if (length > LONGEST_NOTE) {
            objections.put("note", tooLong(LONGEST_NOTE, length));
        }
        return objections;
    }

    private static String tooLong(int most, int length) {
        return "That is too long for us: " + most + " characters is the"
               + " most, and this is " + length + ".";
    }

    /**
     * A text as it is kept (5.2): each end of line one line feed,
     * without the empty lines before it and the blank space after.
     *
     * @return the empty text for one that is absent or all blank
     */
    public static String kept(String text) {
        if (text == null) {
            return "";
        }
        StringBuffer kept = new StringBuffer(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r') {
                kept.append('\n');
                if (i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
            } else {
                kept.append(c);
            }
        }
        int end = kept.length();
        while (end > 0 && Character.isWhitespace(kept.charAt(end - 1))) {
            end--;
        }
        kept.setLength(end);
        // The first line that is not blank keeps the space it begins
        // with: an indented line is a line of its own kind (TEXT-1).
        int start = 0;
        for (int i = 0; i < kept.length()
                && Character.isWhitespace(kept.charAt(i)); i++) {
            if (kept.charAt(i) == '\n') {
                start = i + 1;
            }
        }
        return kept.toString().substring(start);
    }

    /**
     * Signs a review of the work as the holder of the account: stores
     * it as an assertion about the latest revision, in answer to the
     * request of which a review is awaited of them, and queues the
     * letter that tells the editor who asked (5).
     *
     * @param work as lately found
     * @return the review as it is kept; null, with nothing stored,
     *         if no review is awaited of them
     * @exception IllegalArgumentException if reviewObjections(...)
     *            is not empty
     */
    public Review sign(final Account account, final Work work,
                       String recommendation, String report, String note) {
        Map objections = reviewObjections(recommendation, report, note);
        if (!objections.isEmpty()) {
            throw new IllegalArgumentException(
                    "the review is not in order: " + objections);
        }
        if (account == null) {
            return null;
        }
        final Review review = new Review();
        review.setRecommendation(recommendation);
        review.setReport(kept(report));
        review.setNote(kept(note).length() == 0 ? null : kept(note));
        return (Review) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                ReviewRequest request = awaited(session, account, work);
                if (request == null) {
                    return null;
                }
                Person asked = new Person();
                asked.setPersonNo(account.getPersonNo());
                Person person = (Person) session.queryOne("person.byNumber",
                        asked, Person.class);
                Assertion assertion = new Assertion();
                assertion.setKind(Assertion.REVIEW);
                assertion.setWorkNo(work.getWorkNo());
                assertion.setRevisionNo(latest(work).getRevisionNo());
                assertion.setPersonNo(account.getPersonNo());
                assertion.setSignedAs(person.getName());
                assertion.setBody(review.getReport());
                assertion = Assertions.store(session, assertion);
                review.setAssertionNo(assertion.getAssertionNo());
                review.setRequestNo(request.getRequestNo());
                session.update("review.insert", review);
                Map letter = new HashMap();
                letter.put("message", "review-returned");
                letter.put("to", request.getAskerAddress());
                letter.put("name", request.getAskerName());
                letter.put("asked", request.getName());
                letter.put("reviewer", person.getName());
                letter.put("title", Submissions.ofWork(session,
                        work.getWorkNo()).getTitle());
                letter.put("handle", request.getHandle());
                letter.put("review",
                           new Integer(assertion.getAssertionNo()));
                queue(session, letter);
                return numbered(session, work, assertion.getAssertionNo());
            }
        });
    }

    /**
     * The review of that number of the work, with its report, if the
     * holder of the account may read it: one of the editors of the
     * work, or whoever signed it (6.2).
     *
     * @param reader null for nobody signed in
     * @return null if there is none for them
     */
    public Review read(final Account reader, final Work work,
                       final int assertionNo) {
        if (reader == null) {
            return null;
        }
        return (Review) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Review review = numbered(session, work, assertionNo);
                if (review == null
                        || (review.getPersonNo() != reader.getPersonNo()
                            && !mayAsk(session, reader, work))) {
                    return null;
                }
                return review;
            }
        });
    }

    /**
     * The review of the work that the holder of the account returned,
     * the latest if there are several, without its report (3.2).
     *
     * @return null if they have returned none
     */
    public Review returnedBy(final Account account, final Work work) {
        if (account == null) {
            return null;
        }
        final Review asked = new Review();
        asked.setWorkNo(work.getWorkNo());
        asked.setPersonNo(account.getPersonNo());
        return (Review) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                List returned = session.query("review.byPerson", asked,
                                              Review.class);
                return returned.isEmpty() ? null : returned.get(0);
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

    static List ofWork(DatabaseSession session, int workNo) {
        ReviewRequest asked = new ReviewRequest();
        asked.setWorkNo(workNo);
        List requests = session.query("request.ofWork", asked,
                                      ReviewRequest.class);
        Review of = new Review();
        of.setWorkNo(workNo);
        List returned = session.query("review.ofWork", of, Review.class);
        List closed = session.query("request.closed", asked,
                                    ReviewRequest.class);
        for (int j = 0; j < requests.size(); j++) {
            ReviewRequest request = (ReviewRequest) requests.get(j);
            for (int i = 0; i < returned.size(); i++) {
                Review review = (Review) returned.get(i);
                if (request.getRequestNo() == review.getRequestNo()) {
                    request.setReview(review);
                }
            }
            request.setClosed(isAmong(closed, request));
        }
        return requests;
    }

    private static boolean isAmong(List requests, ReviewRequest request) {
        for (int i = 0; i < requests.size(); i++) {
            if (((ReviewRequest) requests.get(i)).getRequestNo()
                    == request.getRequestNo()) {
                return true;
            }
        }
        return false;
    }

    private static ReviewRequest awaited(DatabaseSession session,
                                         Account account, Work work) {
        ReviewRequest asked = new ReviewRequest();
        asked.setWorkNo(work.getWorkNo());
        asked.setPersonNo(new Integer(account.getPersonNo()));
        List awaited = session.query("request.awaited", asked,
                                     ReviewRequest.class);
        return awaited.isEmpty() ? null : (ReviewRequest) awaited.get(0);
    }

    /** The review of that number of the work with its report, or null. */
    private static Review numbered(DatabaseSession session, Work work,
                                   int assertionNo) {
        Review asked = new Review();
        asked.setAssertionNo(assertionNo);
        asked.setWorkNo(work.getWorkNo());
        Review review = (Review) session.queryOne("review.numbered", asked,
                                                  Review.class);
        if (review != null) {
            review.setReport(Assertions.text(session, assertionNo));
        }
        return review;
    }

    /** Whether the account is that of one of the editors of the work. */
    public static boolean mayAsk(DatabaseSession session, Account account,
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
        // A decision made since it was asked has closed it
        // (DECISION-1, 6.1).
        ReviewRequest of = new ReviewRequest();
        of.setWorkNo(request.getWorkNo());
        if (isAmong(session.query("request.closed", of,
                                  ReviewRequest.class), request)) {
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
