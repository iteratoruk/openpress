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
 * Asking people to review a paper, and their answers, against the
 * scratch database.  The section numbers are those of the note
 * doc/review.txt (REVIEW-1).
 */
public class ReviewsTest extends TestCase {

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

    public ReviewsTest(String name) {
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

    /** 3.1 */
    public void testTheEditorsOfAWorkAreItsJournalsEditorsButNotItsSubmitter()
            throws Exception {
        assert("an editor, of his own paper", !reviews.mayAsk(miles, his));
        assert("the other editor", reviews.mayAsk(helen, his));
        assert("an editor, of another's paper", reviews.mayAsk(miles, hers));
        assert("an author who edits nothing", !reviews.mayAsk(eileen, hers));
        assert("a stranger", !reviews.mayAsk(frank, his));
        assert("nobody", !reviews.mayAsk(null, his));
        journals.appoint("logic", "F.M.Stenton@example.ac.uk");
        assert("another journal's editor", !reviews.mayAsk(frank, his));
    }

    /** 3.3, 3.6, 7 */
    public void testAskingStoresTheRequest() throws Exception {
        ReviewRequest returned = reviews.ask(helen, his, " Frank Stenton ",
                                             "F.Stenton@example.org");
        ReviewRequest request = only(his);
        assertEquals(returned.getRequestNo(), request.getRequestNo());
        assertEquals("Frank Stenton", request.getName());
        assertEquals("F.Stenton@example.org", request.getAddress());
        assertEquals(helen.getPersonNo(), request.getAskedBy());
        assertEquals("Helen Cam", request.getAskerName());
        assertEquals(his.getHandle(), request.getHandle());
        assertEquals("asked", request.getStanding());
        assert("no time of asking", request.getAskedAt() != null);
        assert(request.getAnsweredAt() == null);
        assertEquals(0, reviews.ofWork(hers.getWorkNo()).size());
    }

    /** 4.3, 7 */
    public void testOnlyTheDigestOfTheTokenIsKept() throws Exception {
        String token = asked();
        assertEquals(32, token.length());
        assertEquals(Secret.sha1(token), scratch.found(
                "select token_digest from op_review_request"));
        assertEquals("f.stenton@example.org", scratch.found(
                "select address_key from op_review_request"));
    }

    /** 4.1, 4.4 */
    public void testThePersonAskedIsWritten() throws Exception {
        asked();
        assertEquals(1, letters().size());
        Map letter = letter();
        assertEquals("review-asked", letter.get("message"));
        assertEquals("F.Stenton@example.org", letter.get("to"));
        assertEquals("Frank Stenton", letter.get("name"));
        assertEquals("Helen Cam", letter.get("editor"));
        assertEquals("The Stubbs Review", letter.get("journal"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("Miles McCarthy and A. N. Other", letter.get("authors"));
        assertEquals(new Long(30), letter.get("days"));
    }

    /** 4.1; LETTER-1, 4.5 */
    public void testTheAbstractIsFoldedForTheLetter() throws Exception {
        asked();
        String folded = (String) letter().get("abstract");
        assert(folded, folded.startsWith("The railway mania of 1845 is"));
        assert(folded, folded.indexOf("understand.\n\nThis paper asks") > 0);
        assert(folded, folded.indexOf('\r') < 0);
        StringTokenizer lines = new StringTokenizer(folded, "\n");
        assert("one line", lines.countTokens() > 3);
        while (lines.hasMoreTokens()) {
            String line = lines.nextToken();
            assert(line, line.length() <= 72);
        }
    }

    /** 3.1 */
    public void testOnlyAnEditorOfTheWorkMayAsk() throws Exception {
        Account[] others = { miles, eileen, frank };
        for (int i = 0; i < others.length; i++) {
            try {
                reviews.ask(others[i], his, "Frank Stenton",
                            "F.Stenton@example.org");
                fail("asked by " + others[i].getAddress());
            } catch (IllegalArgumentException e) {
            }
        }
        assertEquals(0, rows("op_review_request"));
        assertEquals(0, letters().size());
    }

    /** 3.4 */
    public void testANameAndAnAddressAreRequired() throws Exception {
        Map objections = reviews.objections(his, " ", "");
        assert("name", objections.get("name") != null);
        assert("address", objections.get("address") != null);
        assertEquals(2, objections.size());
        StringBuffer long_ = new StringBuffer();
        for (int i = 0; i < 201; i++) {
            long_.append('x');
        }
        assert("a long name", reviews.objections(his, long_.toString(),
                "F.Stenton@example.org").get("name") != null);
        assert("no address", reviews.objections(his, "Frank Stenton",
                "Frank Stenton, Reading").get("address") != null);
        assertEquals(0, reviews.objections(his, "Frank Stenton",
                "F.Stenton@example.org").size());
        try {
            reviews.ask(helen, his, "Frank Stenton", "Reading");
            fail("asked nowhere");
        } catch (IllegalArgumentException e) {
        }
        assertEquals(0, rows("op_review_request"));
    }

    /** 3.5 */
    public void testTheSubmitterIsNotAsked() throws Exception {
        Map objections = reviews.objections(his, "M. McCarthy",
                "MILES.McCarthy@Example.ac.uk");
        assert("the author was asked", objections.get("address") != null);
        assertEquals(0, reviews.objections(hers, "M. McCarthy",
                "MILES.McCarthy@Example.ac.uk").size());
    }

    /** 3.5 */
    public void testNobodyIsAskedTwiceAtOnce() throws Exception {
        String token = asked();
        assert("asked twice", reviews.objections(his, "F. M. Stenton",
                "f.stenton@EXAMPLE.org").get("address") != null);
        assertEquals("of another paper", 0, reviews.objections(hers,
                "Frank Stenton", "F.Stenton@example.org").size());
        reviews.answer(token, frank, false);
        assertEquals("after declining", 0, reviews.objections(his,
                "Frank Stenton", "F.Stenton@example.org").size());
        reviews.answer(asked(), frank, true);
        assert("after agreeing", reviews.objections(his, "Frank Stenton",
                "F.Stenton@example.org").get("address") != null);
    }

    /** 3.5, 4.4: somebody who let the time pass may be asked again. */
    public void testARequestLapses() throws Exception {
        Reviews impatient = new Reviews(scratch.database(), 0);
        String token = asked(impatient, "Frank Stenton",
                             "F.Stenton@example.org");
        assertEquals("lapsed", only(his).getStanding());
        assert("usable", reviews.usable(token, frank) == null);
        assert("answered", reviews.answer(token, frank, true) == null);
        assert(!submissions.maySee(frank, his));
        assertEquals(0, reviews.objections(his, "Frank Stenton",
                "F.Stenton@example.org").size());
    }

    /** 5.1, 5.4 */
    public void testALinkLeadsToItsRequest() throws Exception {
        String token = asked();
        ReviewRequest request = reviews.usable(token, frank);
        assertEquals(his.getHandle(), request.getHandle());
        assertEquals(his.getWorkNo(), request.getWorkNo());
        assertEquals("Helen Cam", request.getAskerName());
        assertEquals("Frank Stenton", request.getName());
        assert("for nobody yet", reviews.usable(token, null) != null);
        assert(reviews.usable("0123456789abcdef0123456789abcdef", frank)
               == null);
        assert(reviews.usable(null, frank) == null);
        assert(reviews.usable(Secret.sha1(token), frank) == null);
    }

    /** 5.3 */
    public void testTheSubmitterCannotUseALink() throws Exception {
        String token = asked();
        assert(reviews.usable(token, miles) == null);
        assert(reviews.answer(token, miles, true) == null);
        assertEquals("asked", only(his).getStanding());
        assert(reviews.usable(token, frank) != null);
    }

    /** 5.5, 6.1 */
    public void testWhoeverAgreesIsAReviewer() throws Exception {
        String token = asked();
        assert("before agreeing", !submissions.maySee(frank, his));
        ReviewRequest answered = reviews.answer(token, frank, true);
        assertEquals("agreed", answered.getAnswer());
        ReviewRequest request = only(his);
        assertEquals("agreed", request.getStanding());
        assert("no time of answer", request.getAnsweredAt() != null);
        // Asked at one address, signed in at another: 5.5.
        assertEquals(new Integer(frank.getPersonNo()), request.getPersonNo());
        assertEquals("Frank Stenton", request.getAnsweredAs());
        assertEquals("F.Stenton@example.org", request.getAddress());
        assert("the reviewer", submissions.maySee(frank, his));
        assert("of that paper only", !submissions.maySee(frank, hers));
    }

    /** 5.5, 6.1 */
    public void testWhoeverDeclinesIsNone() throws Exception {
        ReviewRequest answered = reviews.answer(asked(), frank, false);
        assertEquals("declined", answered.getAnswer());
        ReviewRequest request = only(his);
        assertEquals("declined", request.getStanding());
        assertEquals("Frank Stenton", request.getAnsweredAs());
        assert(!submissions.maySee(frank, his));
    }

    /** 5.6 */
    public void testTheEditorWhoAskedIsToldTheAnswer() throws Exception {
        reviews.answer(asked(reviews, "F. M. Stenton",
                             "F.Stenton@example.org"), frank, true);
        assertEquals(2, letters().size());
        Map letter = letter();
        assertEquals("review-agreed", letter.get("message"));
        assertEquals("Helen.Cam@example.ac.uk", letter.get("to"));
        assertEquals("Helen Cam", letter.get("name"));
        assertEquals("F. M. Stenton", letter.get("asked"));
        assertEquals("Frank Stenton", letter.get("reviewer"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals(his.getHandle(), letter.get("handle"));
        reviews.answer(asked(reviews, "Eileen Power",
                             "Eileen.Power@example.ac.uk"), eileen, false);
        assertEquals(4, letters().size());
        assertEquals("review-declined", letter().get("message"));
        assertEquals("Eileen Power", letter().get("asked"));
    }

    /** 5.8 */
    public void testARequestIsAnsweredOnce() throws Exception {
        String token = asked();
        reviews.answer(token, frank, false);
        assert(reviews.usable(token, frank) == null);
        assert(reviews.answer(token, frank, true) == null);
        assertEquals("declined", only(his).getStanding());
        assertEquals(2, letters().size());
        assert(!submissions.maySee(frank, his));
    }

    /** 6.2 */
    public void testTheWorksOneReviewsLatestAgreedFirst() throws Exception {
        reviews.answer(asked(), frank, true);
        reviews.ask(miles, hers, "Frank Stenton", "F.Stenton@example.org");
        String second = (String) letter().get("token");
        assertEquals("asked is not agreed", 1,
                     reviews.ofReviewer(frank.getPersonNo()).size());
        reviews.answer(second, frank, true);
        works.revise(hers.getHandle(),
                     paper("Medieval People, revised", "Eileen Power"));
        List reviewing = reviews.ofReviewer(frank.getPersonNo());
        assertEquals(2, reviewing.size());
        ReviewRequest latest = (ReviewRequest) reviewing.get(0);
        assertEquals(hers.getHandle(), latest.getHandle());
        assertEquals("Medieval People, revised", latest.getTitle());
        assertEquals("The Stubbs Review", latest.getJournalTitle());
        assert(latest.getAnsweredAt() != null);
        assertEquals(his.getHandle(),
                     ((ReviewRequest) reviewing.get(1)).getHandle());
        assertEquals(0, reviews.ofReviewer(eileen.getPersonNo()).size());
    }

    /** 6.3 */
    public void testAskingIsNoEventOfTheWork() throws Exception {
        int events = rows("op_work_event");
        reviews.answer(asked(), frank, true);
        assertEquals(events, rows("op_work_event"));
        assertEquals("submitted", works.find(his.getHandle()).getState());
    }

    /** 7 */
    public void testARequestIsNeverRemoved() throws Exception {
        asked();
        try {
            scratch.run("delete from op_review_request");
            fail("removed");
        } catch (SQLException e) {
        }
        assertEquals(1, rows("op_review_request"));
    }
}
