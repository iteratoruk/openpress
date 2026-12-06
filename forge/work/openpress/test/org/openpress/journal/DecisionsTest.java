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
 * The editors' decisions, against the scratch database.  The section
 * numbers are those of the note doc/decision.txt (DECISION-1).
 */
public class DecisionsTest extends TestCase {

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
    private Decisions decisions;
    private Accounts accounts;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;
    private Work hers;

    public DecisionsTest(String name) {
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
            accounts = new Accounts(scratch.database(), 259200);
            journals = new Journals(scratch.database());
            works = new Works(scratch.database(),
                              new FileStore(scratch.root()), "1999.1");
            submissions = new Submissions(scratch.database(), works);
            reviews = new Reviews(scratch.database(), 2592000);
            decisions = new Decisions(scratch.database());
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

    private static final String WORDS =
        "Dear Mr McCarthy,\n\nWe should like to publish this, once its"
        + " second table adds up.";

    private static String text(int length) {
        StringBuffer text = new StringBuffer();
        while (text.length() < length) {
            text.append("All work and no play. ");
        }
        text.setLength(length - 1);
        return text.append('.').toString();
    }

    /** The work as it now is. */
    private Work now(Work work) {
        return works.find(work.getHandle());
    }

    private String lastEvent(Work work) throws Exception {
        return scratch.found("select event from op_work_event where sequence ="
                + " (select max(sequence) from op_work_event where work_no = "
                + work.getWorkNo() + ")");
    }

    /** The letters queued of one kind. */
    private List letters(String kind) throws Exception {
        List all = letters();
        List some = new ArrayList();
        for (int i = 0; i < all.size(); i++) {
            if (kind.equals(((Map) all.get(i)).get("message"))) {
                some.add(all.get(i));
            }
        }
        return some;
    }

    /** 3.1, 2 */
    public void testAWorkIsOpenUntilItsLatestRevisionIsDecided()
            throws Exception {
        assert("not open when new", decisions.isOpen(his));
        assert(decisions.decide(helen, his, "revise", WORDS) != null);
        assert("open though decided", !decisions.isOpen(now(his)));
        assert("another paper closed with it", decisions.isOpen(hers));
        works.revise(his.getHandle(),
                     paper("The Speculative Public", "Miles McCarthy"));
        assert("not open when revised", decisions.isOpen(now(his)));
        assert(decisions.decide(helen, now(his), "accept", WORDS) != null);
        works.revise(his.getHandle(),
                     paper("The Speculative Public", "Miles McCarthy"));
        assert("open after it was accepted", !decisions.isOpen(now(his)));
        assert(decisions.decide(miles, hers, "reject", WORDS) != null);
        assert("open after it was rejected", !decisions.isOpen(now(hers)));
    }

    /** 4.1 */
    public void testWhatIsWrongWithADecisionIsSaidByField()
            throws Exception {
        assert(decisions.objections("accept", WORDS).isEmpty());
        assert(decisions.objections("revise", text(10000)).isEmpty());
        assert(decisions.objections("reject", "No.").isEmpty());
        Map nothing = decisions.objections(null, " \r\n ");
        assertEquals(2, nothing.size());
        assert(nothing.containsKey("decision"));
        assert(nothing.containsKey("words"));
        Map undecided = decisions.objections("perhaps", text(10001));
        assertEquals(2, undecided.size());
        assert((String) undecided.get("words"),
               ((String) undecided.get("words")).indexOf("10001") >= 0);
    }

    /** 5.1, 5.2 */
    public void testADecisionIsAnAssertionOfTheEditor() throws Exception {
        Decision made = decisions.decide(helen, his, "revise",
                                         "\r\n" + WORDS + "\r\n");
        assert("nothing decided", made != null);
        assert("no number", made.getAssertionNo() > 0);
        assertEquals("revise", made.getDecision());
        assertEquals(WORDS, made.getWords());
        assertEquals(his.getWorkNo(), made.getWorkNo());
        assertEquals(1, made.getRevisionNo());
        assertEquals(helen.getPersonNo(), made.getPersonNo());
        assertEquals("Helen Cam", made.getSignedAs());
        assert("no time", made.getAssertedAt() != null);
        assertEquals("decision", scratch.found("select kind from op_assertion"
                + " where assertion_no = " + made.getAssertionNo()));
        assertEquals(1, rows("op_decision"));
    }

    /** 5.1 */
    public void testADecisionIsAboutTheLatestRevision() throws Exception {
        works.revise(his.getHandle(),
                     paper("The Speculative Public", "Miles McCarthy"));
        // Whatever the caller has in hand.
        assertEquals(2, decisions.decide(helen, his, "accept",
                                         WORDS).getRevisionNo());
    }

    /** 5.5 */
    public void testEachDecisionIsAnEventOfTheWorkAndSetsItsState()
            throws Exception {
        Work third = submissions.submit(eileen, "stubbs",
                paper("The Wool Trade", "Eileen Power"));
        decisions.decide(helen, his, "accept", WORDS);
        decisions.decide(miles, hers, "revise", WORDS);
        decisions.decide(helen, third, "reject", WORDS);
        assertEquals("accepted", now(his).getState());
        assertEquals("accepted", lastEvent(his));
        assertEquals("awaiting revision", now(hers).getState());
        assertEquals("revision asked", lastEvent(hers));
        assertEquals("rejected", now(third).getState());
        assertEquals("rejected", lastEvent(third));
        assertEquals(String.valueOf(helen.getPersonNo()), scratch.found(
                "select person_no from op_work_event where work_no = "
                + his.getWorkNo() + " and event = 'accepted'"));
        assertEquals(0, works.disagreements().size());
    }

    /** 5.3 */
    public void testThereIsOneDecisionToARevision() throws Exception {
        assert(decisions.decide(helen, his, "revise", WORDS) != null);
        scratch.run("delete from job");
        assert("decided twice",
               decisions.decide(helen, now(his), "accept", WORDS) == null);
        assertEquals(1, rows("op_decision"));
        assertEquals("awaiting revision", now(his).getState());
        assertEquals(0, letters().size());
        try {
            scratch.run("insert into op_decision values (9999, "
                        + his.getWorkNo() + ", 1, 0, 'accept')");
            fail("a second decision of one revision");
        } catch (SQLException e) {
        }
    }

    /** 5.3; REVIEW-1, 3.1 */
    public void testNobodyButAnEditorOfTheWorkDecides() throws Exception {
        assert("its submitter, though an editor of the journal",
               decisions.decide(miles, his, "accept", WORDS) == null);
        assert("a stranger",
               decisions.decide(frank, his, "accept", WORDS) == null);
        assert("nobody", decisions.decide(null, his, "accept", WORDS) == null);
        assertEquals(0, rows("op_decision"));
        assertEquals(0, rows("op_assertion"));
        assertEquals("submitted", now(his).getState());
        assertEquals(0, letters().size());
    }

    /** 5.1, 4.1 */
    public void testADecisionThatIsNotInOrderIsNotMade() throws Exception {
        try {
            decisions.decide(helen, his, "perhaps", WORDS);
            fail("decided");
        } catch (IllegalArgumentException e) {
        }
        try {
            decisions.decide(helen, his, "accept", "  ");
            fail("decided");
        } catch (IllegalArgumentException e) {
        }
        assertEquals(0, rows("op_decision"));
        assertEquals(0, letters().size());
        assert(decisions.isOpen(now(his)));
    }

    /** 5.4 */
    public void testADecisionIsNeverChangedOrRemoved() throws Exception {
        decisions.decide(helen, his, "reject", WORDS);
        try {
            scratch.run("update op_decision set decision = 'accept'");
            fail("changed");
        } catch (SQLException e) {
        }
        try {
            scratch.run("delete from op_decision");
            fail("removed");
        } catch (SQLException e) {
        }
        assertEquals("reject", scratch.found(
                "select decision from op_decision"));
    }

    /** 5.6 */
    public void testTheAuthorIsWrittenTo() throws Exception {
        Decision made = decisions.decide(helen, his, "revise", WORDS);
        assertEquals(1, letters().size());
        Map letter = letter();
        assertEquals("decision-made", letter.get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter.get("to"));
        assertEquals("Miles McCarthy", letter.get("name"));
        assertEquals("The Stubbs Review", letter.get("journal"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("1999.1/0001", letter.get("handle"));
        assertEquals("revise", letter.get("decision"));
        assertEquals("Helen Cam", letter.get("editor"));
        assertEquals(String.valueOf(made.getAssertionNo()),
                     String.valueOf(letter.get("number")));
        // The editor's words do not go by mail.
        assertEquals(9, letter.size());
        String body = scratch.found("select body from job");
        assert(body, body.indexOf("second table") < 0);
    }

    /** 5.6 */
    public void testThoseAskedAreWrittenToAccordingToHowTheyStand()
            throws Exception {
        Account mary = JournalsTest.open(scratch, accounts, "Mary Bateson",
                                         "M.Bateson@example.ac.uk");
        // Returned a review; agreed and has not; has not answered;
        // declined; let the time pass.
        agreed(frank, his, "F.Stenton@example.org");
        reviews.sign(frank, his, "revise", REPORT, null);
        agreed(eileen, his, "E.Power@example.org");
        reviews.ask(helen, his, "George Boole", "G.Boole@example.org");
        reviews.ask(helen, his, "Mary Bateson", "Bateson@example.org");
        reviews.answer((String) letter().get("token"), mary, false);
        new Reviews(scratch.database(), 0).ask(helen, his, "Late Comer",
                                               "Late@example.org");
        scratch.run("delete from job");

        decisions.decide(helen, his, "accept", WORDS);

        assertEquals(1, letters("decision-made").size());
        List thanked = letters("decision-reviewer");
        assertEquals(1, thanked.size());
        Map thanks = (Map) thanked.get(0);
        assertEquals("F.Stenton@example.org", thanks.get("to"));
        assertEquals("F. M. Stenton", thanks.get("name"));
        assertEquals("accept", thanks.get("decision"));
        assertEquals("The Speculative Public", thanks.get("title"));
        assertEquals("The Stubbs Review", thanks.get("journal"));
        assertEquals(6, thanks.size());
        List released = letters("review-not-needed");
        assertEquals(2, released.size());
        assertEquals("E.Power@example.org",
                     ((Map) released.get(0)).get("to"));
        assertEquals("G.Boole@example.org",
                     ((Map) released.get(1)).get("to"));
        assertEquals("George Boole", ((Map) released.get(1)).get("name"));
        assertEquals("The Speculative Public",
                     ((Map) released.get(1)).get("title"));
        assertEquals(5, ((Map) released.get(1)).size());
        assertEquals(4, letters().size());
    }

    /** 5.6: nobody is thanked twice. */
    public void testAReviewerIsToldOfTheDecisionThatFollowedTheirReview()
            throws Exception {
        agreed();
        reviews.sign(frank, his, "revise", REPORT, null);
        decisions.decide(helen, his, "revise", WORDS);
        works.revise(his.getHandle(),
                     paper("The Speculative Public", "Miles McCarthy"));
        scratch.run("delete from job");
        decisions.decide(helen, now(his), "accept", WORDS);
        assertEquals(1, letters().size());
        assertEquals("decision-made", letter().get("message"));
    }

    /** 6.1 */
    public void testADecisionClosesTheRequestsMadeBeforeIt()
            throws Exception {
        agreed(eileen, his, "E.Power@example.org");
        reviews.ask(helen, his, "George Boole", "G.Boole@example.org");
        String token = (String) letter().get("token");
        assert(reviews.awaited(eileen, his) != null);
        assert(reviews.usable(token, frank) != null);

        decisions.decide(helen, his, "revise", WORDS);

        assert("a review still awaited", reviews.awaited(eileen, his) == null);
        assert("a review signed",
               reviews.sign(eileen, his, "accept", REPORT, null) == null);
        assert("a link still good", reviews.usable(token, null) == null);
        assert("an answer taken",
               reviews.answer(token, frank, true) == null);
        List requests = reviews.ofWork(his.getWorkNo());
        assert(((ReviewRequest) requests.get(0)).isClosed());
        assert(((ReviewRequest) requests.get(1)).isClosed());
        // They stay closed when the paper comes back revised.
        works.revise(his.getHandle(),
                     paper("The Speculative Public", "Miles McCarthy"));
        assert(reviews.awaited(eileen, now(his)) == null);
        assert(reviews.usable(token, null) == null);
    }

    /** 6.2 */
    public void testNobodyIsAskedToReviewAWorkThatIsNotOpen()
            throws Exception {
        assert(reviews.objections(his, "George Boole",
                                  "G.Boole@example.org").isEmpty());
        decisions.decide(helen, his, "revise", WORDS);
        Map objections = reviews.objections(now(his), "George Boole",
                                            "G.Boole@example.org");
        assertEquals(1, objections.size());
        assert(objections.containsKey("form"));
        try {
            reviews.ask(helen, now(his), "George Boole",
                        "G.Boole@example.org");
            fail("asked");
        } catch (IllegalArgumentException e) {
        }
        assertEquals(0, rows("op_review_request"));
    }

    /** 6.1, 6.2: the revised paper is open, and so to new requests. */
    public void testARequestMadeOfTheRevisedPaperIsOpen() throws Exception {
        decisions.decide(helen, his, "revise", WORDS);
        works.revise(his.getHandle(),
                     paper("The Speculative Public", "Miles McCarthy"));
        agreed(frank, now(his), "F.Stenton@example.org");
        assert(reviews.awaited(frank, now(his)) != null);
        assert(!only(his).isClosed());
        assertEquals(2, reviews.sign(frank, now(his), "accept", REPORT,
                                     null).getRevisionNo());
    }

    /** 7.2, 7.3 */
    public void testADecisionIsReadByTheAuthorAndTheEditorsOfTheWork()
            throws Exception {
        agreed();
        agreed(eileen, his, "E.Power@example.org");
        reviews.sign(frank, his, "reject", REPORT, "Between ourselves.");
        int number = decisions.decide(helen, his, "revise",
                                      WORDS).getAssertionNo();
        Decision authors = decisions.read(miles, his, number);
        assert("the author", authors != null);
        assertEquals("revise", authors.getDecision());
        assertEquals(WORDS, authors.getWords());
        assertEquals("Helen Cam", authors.getSignedAs());
        assertEquals(1, authors.getReports().size());
        assertEquals(REPORT, authors.getReports().get(0));
        Decision editors = decisions.read(helen, his, number);
        assert("an editor of the work", editors != null);
        assertEquals(1, editors.getReports().size());
        assert("a reviewer who returned a review",
               decisions.read(frank, his, number) == null);
        assert("a reviewer who did not",
               decisions.read(eileen, his, number) == null);
        assert("nobody", decisions.read(null, his, number) == null);
        assert("of another work", decisions.read(helen, hers, number) == null);
        assert("no such decision",
               decisions.read(helen, his, number + 1) == null);
        assert("a review is no decision",
               decisions.read(helen, his, number - 1) == null);
        assert(decisions.mayRead(miles, his));
        assert(decisions.mayRead(helen, his));
        assert(!decisions.mayRead(frank, his));
        assert(!decisions.mayRead(null, his));
    }

    /** 7.3 */
    public void testReportsGoWithTheDecisionThatFollowedThem()
            throws Exception {
        agreed();
        reviews.sign(frank, his, "revise", "The first report.", null);
        int first = decisions.decide(helen, his, "revise",
                                     WORDS).getAssertionNo();
        works.revise(his.getHandle(),
                     paper("The Speculative Public", "Miles McCarthy"));
        agreed(eileen, now(his), "E.Power@example.org");
        agreed(frank, now(his), "Stenton@example.org");
        reviews.sign(eileen, now(his), "accept", "The second report.", null);
        reviews.sign(frank, now(his), "accept", "The third report.", null);
        int second = decisions.decide(helen, now(his), "accept",
                                      WORDS).getAssertionNo();
        List early = decisions.read(miles, his, first).getReports();
        assertEquals(1, early.size());
        assertEquals("The first report.", early.get(0));
        List late = decisions.read(miles, his, second).getReports();
        assertEquals(2, late.size());
        assertEquals("The second report.", late.get(0));
        assertEquals("The third report.", late.get(1));
    }

    /** 7.4 */
    public void testTheDecisionsOfAWorkAreListedTheEarliestFirst()
            throws Exception {
        assertEquals(0, decisions.ofWork(his.getWorkNo()).size());
        decisions.decide(helen, his, "revise", WORDS);
        works.revise(his.getHandle(),
                     paper("The Speculative Public", "Miles McCarthy"));
        decisions.decide(helen, now(his), "accept", WORDS);
        List made = decisions.ofWork(his.getWorkNo());
        assertEquals(2, made.size());
        assertEquals("revise", ((Decision) made.get(0)).getDecision());
        assertEquals("accept", ((Decision) made.get(1)).getDecision());
        assertEquals(2, ((Decision) made.get(1)).getRevisionNo());
        assertEquals(0, decisions.ofWork(hers.getWorkNo()).size());
    }
}
