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

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

import junit.framework.TestCase;

import com.iterator.commons.literal.ObjectLiteral;
import com.iterator.commons.secret.Secret;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Reviews returned by those who agreed to review, against the
 * scratch database.  The section numbers are those of the note
 * doc/review-2.txt (REVIEW-2).
 */
public class ReturnedReviewsTest extends TestCase {

    private static final String LONG_ABSTRACT =
        "The railway mania of 1845 is usually told as a story of folly: of"
        + " clergymen, widows and servants drawn by the promise of easy wealth"
        + " into schemes they did not understand.\r\n\r\nThis paper asks who"
        + " the investors of 1845 actually were.";

    private Scratch scratch;
    private Journals journals;
    private Works works;
    private Submissions submissions;
    private Reviews reviews;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;
    private Work hers;

    public ReturnedReviewsTest(String name) {
        super(name);
    }

    /**
     * The Stubbs Review, edited by Miles McCarthy and Helen Cam, with
     * a paper of his and a paper of Eileen Power's; and Frank
     * Stenton, who has an account and nothing to do with either.
     */
    protected void setUp() {
        try {
            scratch = new Scratch();
            Accounts accounts = new Accounts(scratch.database(), 259200);
            journals = new Journals(scratch.database());
            works = new Works(scratch.database(),
                              new FileStore(scratch.root()), "1999.1");
            submissions = new Submissions(scratch.database(), works);
            reviews = new Reviews(scratch.database(), 2592000);
            journals.found("stubbs", "The Stubbs Review");
            journals.found("logic", "Oxford Logic Papers");
            miles = JournalsTest.open(scratch, accounts, "Miles McCarthy",
                                      "Miles.McCarthy@example.ac.uk");
            helen = JournalsTest.open(scratch, accounts, "Helen Cam",
                                      "Helen.Cam@example.ac.uk");
            eileen = JournalsTest.open(scratch, accounts, "Eileen Power",
                                       "Eileen.Power@example.ac.uk");
            frank = JournalsTest.open(scratch, accounts, "Frank Stenton",
                                      "F.M.Stenton@example.ac.uk");
            journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
            journals.appoint("stubbs", "Helen.Cam@example.ac.uk");
            his = submissions.submit(miles, "stubbs",
                    paper("The Speculative Public", "Miles McCarthy"));
            hers = submissions.submit(eileen, "stubbs",
                    paper("Medieval People", "Eileen Power"));
            scratch.run("delete from job");
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            scratch.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private Manuscript paper(String title, String author) {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle(title);
        manuscript.setAbstract(LONG_ABSTRACT);
        manuscript.addAuthor(author, null);
        manuscript.addAuthor("A. N. Other", "Oxford");
        manuscript.addFile("paper.tex", scratch.written("paper.tex",
                "\\documentclass{article}\n"));
        return manuscript;
    }

    private List letters() throws Exception {
        String bodies = scratch.found("select body from job"
                + " where queue = 'mail' order by sequence");
        List letters = new ArrayList();
        if (bodies.length() == 0) {
            return letters;
        }
        StringTokenizer lines = new StringTokenizer(bodies, "\n");
        while (lines.hasMoreTokens()) {
            letters.add(ObjectLiteral.read(lines.nextToken()));
        }
        return letters;
    }

    /** The latest letter queued. */
    private Map letter() throws Exception {
        List letters = letters();
        return (Map) letters.get(letters.size() - 1);
    }

    /** Helen asks Frank Stenton to review Miles's paper; the token. */
    private String asked() throws Exception {
        return asked(reviews, "Frank Stenton", "F.Stenton@example.org");
    }

    private String asked(Reviews with, String name,
                         String address) throws Exception {
        with.ask(helen, his, name, address);
        return (String) letter().get("token");
    }

    private ReviewRequest only(Work work) {
        List requests = reviews.ofWork(work.getWorkNo());
        assertEquals(1, requests.size());
        return (ReviewRequest) requests.get(0);
    }

    private int rows(String table) throws Exception {
        return Integer.parseInt(scratch.found("select count(*) from " + table));
    }

    private static final String REPORT =
        "This is a careful paper.\n\nIts second table does not add up.";

    /** Helen asks somebody at an address, and that account agrees. */
    private void agreed(Account who, Work work, String address)
            throws Exception {
        reviews.ask(helen, work, "F. M. Stenton", address);
        assert(reviews.answer((String) letter().get("token"), who, true)
               != null);
    }

    /** Frank Stenton agrees to review Miles's paper. */
    private void agreed() throws Exception {
        agreed(frank, his, "F.Stenton@example.org");
    }

    private static String text(int length) {
        StringBuffer text = new StringBuffer();
        while (text.length() < length) {
            text.append("All work and no play. ");
        }
        text.setLength(length - 1);
        return text.append('.').toString();
    }

    /** 3.1 */
    public void testAReviewIsAwaitedOfWhoeverAgreed() throws Exception {
        assert("not asked yet", reviews.awaited(frank, his) == null);
        String token = asked();
        assert("asked, not agreed", reviews.awaited(frank, his) == null);
        reviews.answer(token, frank, true);
        ReviewRequest awaited = reviews.awaited(frank, his);
        assert("agreed", awaited != null);
        assertEquals(only(his).getRequestNo(), awaited.getRequestNo());
        assert("of another paper", reviews.awaited(frank, hers) == null);
        assert("the editor", reviews.awaited(helen, his) == null);
        assert("the author", reviews.awaited(miles, his) == null);
        assert("nobody", reviews.awaited(null, his) == null);
    }

    /** 3.1 */
    public void testNoReviewIsAwaitedOfWhoeverDeclined() throws Exception {
        reviews.answer(asked(), frank, false);
        assert(reviews.awaited(frank, his) == null);
    }

    /** 4.1 */
    public void testWhatIsWrongWithAReviewIsSaidByField() throws Exception {
        assert(reviews.reviewObjections("accept", REPORT, null).isEmpty());
        assert(reviews.reviewObjections("revise", REPORT, "").isEmpty());
        assert(reviews.reviewObjections("reject", text(40000),
                                        text(2000)).isEmpty());
        Map nothing = reviews.reviewObjections(null, " \r\n ", null);
        assertEquals(2, nothing.size());
        assert(nothing.containsKey("recommendation"));
        assert(nothing.containsKey("report"));
        Map undecided = reviews.reviewObjections("perhaps", REPORT, null);
        assertEquals(1, undecided.size());
        assert(undecided.containsKey("recommendation"));
        Map tooLong = reviews.reviewObjections("accept", text(40001),
                                            text(2001));
        assertEquals(2, tooLong.size());
        assert((String) tooLong.get("report"),
               ((String) tooLong.get("report")).indexOf("40001") >= 0);
        assert((String) tooLong.get("note"),
               ((String) tooLong.get("note")).indexOf("2001") >= 0);
    }

    /** 5.2: the lengths are counted of what is kept. */
    public void testLineEndsDoNotCountTwice() throws Exception {
        StringBuffer lines = new StringBuffer();
        for (int i = 0; i < 20000; i++) {
            lines.append("x\r\n");
        }
        assert(reviews.reviewObjections("accept", lines.toString(),
                                        null).isEmpty());
    }

    /** 5.1, 2 */
    public void testSigningStoresTheReviewAsAnAssertion() throws Exception {
        agreed();
        Review signed = reviews.sign(frank, his, "revise", REPORT,
                                     "Not for the author: I know him.");
        assert("nothing signed", signed != null);
        assert("no number", signed.getAssertionNo() > 0);
        assertEquals("revise", signed.getRecommendation());
        assertEquals(REPORT, signed.getReport());
        assertEquals("Not for the author: I know him.", signed.getNote());
        assertEquals(his.getWorkNo(), signed.getWorkNo());
        assertEquals(1, signed.getRevisionNo());
        assertEquals(frank.getPersonNo(), signed.getPersonNo());
        assertEquals("Frank Stenton", signed.getSignedAs());
        assertEquals(only(his).getRequestNo(), signed.getRequestNo());
        assert("no time", signed.getAssertedAt() != null);
        assertEquals("review", scratch.found("select kind from op_assertion"
                + " where assertion_no = " + signed.getAssertionNo()));
        assertEquals(REPORT, scratch.found("select body from"
                + " op_assertion_text where assertion_no = "
                + signed.getAssertionNo()));
        assertEquals(1, rows("op_review"));
    }

    /** 5.1 */
    public void testAReviewIsAboutTheLatestRevision() throws Exception {
        agreed();
        works.revise(his.getHandle(),
                     paper("The Speculative Public", "Miles McCarthy"));
        Review signed = reviews.sign(frank, works.find(his.getHandle()),
                                     "accept", REPORT, null);
        assertEquals(2, signed.getRevisionNo());
    }

    /** 5.2 */
    public void testLineEndsAndBlankSpaceAreTidied() throws Exception {
        assertEquals("  Indented.\nSecond line.\nThird.\n\nLast.",
                Reviews.kept("\r\n  \r\n  Indented.\r\nSecond line.\rThird."
                             + "\n\nLast. \r\n\r\n \t"));
        assertEquals("", Reviews.kept(" \r\n\t"));
        assertEquals("", Reviews.kept(null));
        agreed();
        Review signed = reviews.sign(frank, his, "accept",
                "\r\nFirst.\r\n\r\nSecond.\r\n", "  \r\n ");
        assertEquals("First.\n\nSecond.", signed.getReport());
        assert("a note of nothing", signed.getNote() == null);
    }

    /** 5.3 */
    public void testARequestIsAnsweredByOneReview() throws Exception {
        agreed();
        assert(reviews.sign(frank, his, "accept", REPORT, null) != null);
        assert("still awaited", reviews.awaited(frank, his) == null);
        assert("signed twice",
               reviews.sign(frank, his, "reject", REPORT, null) == null);
        assertEquals(1, rows("op_review"));
        assertEquals(1, rows("op_assertion"));
    }

    /** 5.3 */
    public void testNothingIsSignedByWhoeverWasNotAsked() throws Exception {
        agreed();
        assert(reviews.sign(helen, his, "accept", REPORT, null) == null);
        assert(reviews.sign(miles, his, "accept", REPORT, null) == null);
        assert(reviews.sign(null, his, "accept", REPORT, null) == null);
        assert(reviews.sign(frank, hers, "accept", REPORT, null) == null);
        assertEquals(0, rows("op_review"));
        assertEquals(0, rows("op_assertion"));
    }

    /** 5.3, 7.2 */
    public void testTheDatabaseRefusesASecondReviewOfARequest()
            throws Exception {
        agreed();
        Review signed = reviews.sign(frank, his, "accept", REPORT, null);
        try {
            scratch.run("insert into op_review values (9999, "
                        + signed.getRequestNo() + ", 'reject', null)");
            fail("a second review of one request");
        } catch (SQLException e) {
        }
        try {
            scratch.run("insert into op_review values (9998, 9998,"
                        + " 'perhaps', null)");
            fail("a recommendation that is none");
        } catch (SQLException e) {
        }
    }

    /** 5.1, 4.1 */
    public void testAReviewThatIsNotInOrderIsNotSigned() throws Exception {
        agreed();
        scratch.run("delete from job");
        try {
            reviews.sign(frank, his, "perhaps", REPORT, null);
            fail("signed");
        } catch (IllegalArgumentException e) {
        }
        try {
            reviews.sign(frank, his, "accept", "  ", null);
            fail("signed");
        } catch (IllegalArgumentException e) {
        }
        assertEquals(0, rows("op_review"));
        assertEquals(0, rows("op_assertion"));
        assertEquals(0, letters().size());
        assert("no longer awaited", reviews.awaited(frank, his) != null);
    }

    /** 5.4 */
    public void testAReviewIsNeverChangedOrRemoved() throws Exception {
        agreed();
        reviews.sign(frank, his, "accept", REPORT, null);
        try {
            scratch.run("update op_review set recommendation = 'reject'");
            fail("changed");
        } catch (SQLException e) {
        }
        try {
            scratch.run("delete from op_review");
            fail("removed");
        } catch (SQLException e) {
        }
        assertEquals("accept", scratch.found(
                "select recommendation from op_review"));
    }

    /** 5.5 */
    public void testTheEditorWhoAskedIsWrittenTo() throws Exception {
        agreed();
        scratch.run("delete from job");
        Review signed = reviews.sign(frank, his, "reject", REPORT,
                                     "A private word.");
        assertEquals(1, letters().size());
        Map letter = letter();
        assertEquals("review-returned", letter.get("message"));
        assertEquals("Helen.Cam@example.ac.uk", letter.get("to"));
        assertEquals("Helen Cam", letter.get("name"));
        assertEquals("F. M. Stenton", letter.get("asked"));
        assertEquals("Frank Stenton", letter.get("reviewer"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("1999.1/0001", letter.get("handle"));
        assertEquals(String.valueOf(signed.getAssertionNo()),
                     String.valueOf(letter.get("review")));
        // Nothing of what the review says goes by mail.
        assertEquals(8, letter.size());
        String body = scratch.found("select body from job");
        assert(body, body.indexOf("reject") < 0);
        assert(body, body.indexOf("careful") < 0);
        assert(body, body.indexOf("private word") < 0);
    }

    /** 6.2 */
    public void testAReviewIsReadByTheEditorsOfTheWorkAndItsSigner()
            throws Exception {
        agreed();
        agreed(eileen, his, "E.Power@example.org");
        int number = reviews.sign(frank, his, "revise", REPORT,
                                  "A private word.").getAssertionNo();
        Review editors = reviews.read(helen, his, number);
        assert("the editor of the work", editors != null);
        assertEquals(REPORT, editors.getReport());
        assertEquals("revise", editors.getRecommendation());
        assertEquals("A private word.", editors.getNote());
        assertEquals("Frank Stenton", editors.getSignedAs());
        Review own = reviews.read(frank, his, number);
        assert("whoever signed it", own != null);
        assertEquals(REPORT, own.getReport());
        assert("the submitter, though an editor of the journal",
               reviews.read(miles, his, number) == null);
        assert("another reviewer of the work",
               reviews.read(eileen, his, number) == null);
        assert("nobody", reviews.read(null, his, number) == null);
        assert("of another work", reviews.read(helen, hers, number) == null);
        assert("no such review", reviews.read(helen, his, number + 1) == null);
    }

    /** 6.4 */
    public void testTheRequestsOfAWorkCarryTheirReviews() throws Exception {
        agreed();
        reviews.ask(helen, his, "Eileen Power", "E.Power@example.org");
        assert(only1(0).getReview() == null);
        Review signed = reviews.sign(frank, his, "accept", REPORT, null);
        Review carried = only1(0).getReview();
        assert("not carried", carried != null);
        assertEquals(signed.getAssertionNo(), carried.getAssertionNo());
        assertEquals("accept", carried.getRecommendation());
        assert("no time", carried.getAssertedAt() != null);
        assert("the other request has one too", only1(1).getReview() == null);
    }

    private ReviewRequest only1(int index) {
        List requests = reviews.ofWork(his.getWorkNo());
        assertEquals(2, requests.size());
        return (ReviewRequest) requests.get(index);
    }

    /** 3.2 */
    public void testWhatSomebodyReturnedIsFound() throws Exception {
        agreed();
        assert(reviews.returnedBy(frank, his) == null);
        Review signed = reviews.sign(frank, his, "accept", REPORT, null);
        Review found = reviews.returnedBy(frank, his);
        assert("not found", found != null);
        assertEquals(signed.getAssertionNo(), found.getAssertionNo());
        assert(reviews.returnedBy(helen, his) == null);
        assert(reviews.returnedBy(frank, hers) == null);
        assert(reviews.returnedBy(null, his) == null);
    }

    /** 7.1, 7.3 */
    public void testALongReportWithItsDashesComesBackWhole()
            throws Exception {
        String report = "\u201cNa\u00efve\u201d \u2014 see \u0141ukasiewicz."
                        + "\n\n" + text(39000);
        agreed();
        int number = reviews.sign(frank, his, "accept", report,
                                  "\u00a35 says he knows.").getAssertionNo();
        Review read = reviews.read(helen, his, number);
        assertEquals(report, read.getReport());
        assertEquals("\u00a35 says he knows.", read.getNote());
    }
}
