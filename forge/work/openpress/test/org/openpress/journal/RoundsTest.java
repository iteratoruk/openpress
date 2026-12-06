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
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The second round of review, against the scratch database.  The
 * section numbers are those of the note doc/round.txt (ROUND-1).
 */
public class RoundsTest extends TestCase {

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
    private Typesettings typesettings;
    private Revisions revisions;
    private Rounds rounds;
    private Accounts accounts;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;
    private Work hers;

    public RoundsTest(String name) {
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
            typesettings = new Typesettings(scratch.database(), works);
            revisions = new Revisions(scratch.database(), works);
            rounds = new Rounds(scratch.database());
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


    private static final String REPLY =
        "Dear Dr Cam,\r\n\r\nThe second table now adds up.\r\n\r\nI have"
        + " _not_ cut the third section, for these reasons.\r\n";

    private static final String REPLY_KEPT =
        "Dear Dr Cam,\n\nThe second table now adds up.\n\nI have"
        + " _not_ cut the third section, for these reasons.";

    /** A typesetting of the latest revision of the work. */
    private void typeset(Work work, String outcome) {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(work.getWorkNo());
        typesetting.setRevisionNo(now(work).getRevisions().size());
        typesetting.setOutcome(outcome);
        if (Typesetting.TYPESET.equals(outcome)) {
            typesetting.setProof("paper.pdf");
            typesetting.setPages(new Integer(3));
        } else {
            typesetting.setReason("TeX stopped at an error.");
        }
        typesettings.record(typesetting);
    }

    /** Helen Cam's decision on a work; its number. */
    private int decided(Work work, String decision) {
        return decisions.decide(helen, work, decision,
                                WORDS).getAssertionNo();
    }

    /** Miles's paper as he has revised it. */
    private Manuscript revised() {
        return paper("The Speculative Public, Revised", "Miles McCarthy");
    }

    private int revisionsOf(Work work) {
        return now(work).getRevisions().size();
    }

    /**
     * The first round of Miles's paper: Frank Stenton reviews it,
     * Helen Cam asks for revision, and Miles sends it again.
     */
    private void firstRound() throws Exception {
        agreed();
        reviews.sign(frank, his, "reject", REPORT, "I know the author.");
        decided(his, Decision.REVISE);
        revisions.revise(miles, his, revised(), REPLY);
    }

    private ReviewRequest last() {
        List requests = reviews.ofWork(his.getWorkNo());
        return (ReviewRequest) requests.get(requests.size() - 1);
    }

    /** 2, 5.1 */
    public void testTheRecordOfARoundIsItsReportsAndTheReplyToItsDecision()
            throws Exception {
        firstRound();
        List read = rounds.read(helen, now(his));
        assertEquals(1, read.size());
        Round first = (Round) read.get(0);
        assertEquals(1, first.getNumber());
        assertEquals(1, first.getRevisionNo());
        assertEquals(1, first.getReports().size());
        assertEquals(REPORT, first.getReports().get(0));
        assertEquals(REPLY_KEPT, first.getReply());
        assertEquals(2, first.getRevisedAs());
        assert(first.getRepliedAt() != null);
    }

    /** 5.3 */
    public void testARoundDecidedButNotAnsweredHasNoReplyYet()
            throws Exception {
        assert("before any decision",
               rounds.read(helen, his).isEmpty());
        agreed();
        reviews.sign(frank, his, "reject", REPORT, null);
        decided(his, Decision.REVISE);
        List read = rounds.read(helen, now(his));
        assertEquals(1, read.size());
        Round first = (Round) read.get(0);
        assert("a reply", first.getReply() == null);
        assertEquals(0, first.getRevisedAs());
        assertEquals(1, first.getReports().size());
    }

    /** 5.3 */
    public void testAReviewerOfTheRevisedPaperReadsTheRoundBefore()
            throws Exception {
        firstRound();
        // Frank Stenton reviewed the first version and is not asked now.
        assert("for a reviewer of the first round only",
               rounds.read(frank, now(his)).isEmpty());
        assert("for the author", rounds.read(miles, now(his)).isEmpty());
        assert("for nobody", rounds.read(null, now(his)).isEmpty());
        // Eileen Power is new to the paper.
        assert("for a stranger", rounds.read(eileen, now(his)).isEmpty());
        reviews.ask(helen, now(his), "Eileen Power", "E.Power@example.org");
        String token = (String) letter().get("token");
        assert("for somebody who has not agreed yet",
               rounds.read(eileen, now(his)).isEmpty());
        reviews.answer(token, eileen, true);
        List hers = rounds.read(eileen, now(his));
        assertEquals(1, hers.size());
        assertEquals(REPORT, ((Round) hers.get(0)).getReports().get(0));
        assertEquals(REPLY_KEPT, ((Round) hers.get(0)).getReply());
        // And Frank Stenton, once he has agreed again.
        agreed();
        assertEquals(1, rounds.read(frank, now(his)).size());
    }

    /** 5.3 */
    public void testEachReadsTheRoundsBeforeTheOneTheyReviewIn()
            throws Exception {
        firstRound();
        agreed();
        agreed(eileen, now(his), "E.Power@example.org");
        reviews.sign(frank, now(his), "revise", "Nearly.", null);
        // Decided without Eileen Power's review, and revised again.
        decisions.decide(helen, now(his), Decision.REVISE, WORDS);
        assert("for somebody told that no review was needed",
               rounds.read(eileen, now(his)).isEmpty());
        assertEquals(1, rounds.read(frank, now(his)).size());
        revisions.revise(miles, now(his), revised(), "Done, I think.");
        // Frank Stenton reviewed in the second round: he reads the
        // first still, and the second only if he reviews in a third.
        assertEquals(1, rounds.read(frank, now(his)).size());
        agreed();
        List read = rounds.read(frank, now(his));
        assertEquals(2, read.size());
        Round second = (Round) read.get(1);
        assertEquals(2, second.getNumber());
        assertEquals(2, second.getRevisionNo());
        assertEquals(1, second.getReports().size());
        assertEquals("Nearly.", second.getReports().get(0));
        assertEquals("Done, I think.", second.getReply());
        assertEquals(3, second.getRevisedAs());
        assertEquals(REPORT, ((Round) read.get(0)).getReports().get(0));
        // The editors read them all.
        assertEquals(2, rounds.read(helen, now(his)).size());
        assert("for an editor who is its author",
               rounds.read(miles, now(his)).isEmpty());
    }

    /** 3.2 */
    public void testAnEarlierReviewerNotAskedNowMayBeAskedAgain()
            throws Exception {
        assert("when new", reviews.askable(his).isEmpty());
        agreed();
        agreed(eileen, his, "E.Power@example.org");
        reviews.ask(helen, his, "George Boole", "G.Boole@example.org");
        reviews.sign(frank, his, "reject", REPORT, null);
        assert("in the round of the review", reviews.askable(his).isEmpty());
        decided(his, Decision.REVISE);
        assert("while it is not open", reviews.askable(now(his)).isEmpty());
        revisions.revise(miles, his, revised(), REPLY);
        // Not Eileen Power, who agreed and returned nothing, nor
        // George Boole, who never answered.
        List askable = reviews.askable(now(his));
        assertEquals(1, askable.size());
        ReviewRequest earlier = (ReviewRequest) askable.get(0);
        assertEquals("F. M. Stenton", earlier.getName());
        assertEquals("F.Stenton@example.org", earlier.getAddress());
        assert(earlier.getReview() != null);
        assertEquals(1, earlier.getReview().getRevisionNo());
        // Asked by hand at that address, he is asked at present.
        reviews.ask(helen, now(his), "Frank Stenton",
                    "f.stenton@EXAMPLE.org");
        assert("once asked", reviews.askable(now(his)).isEmpty());
    }

    /** 3.2, 3.3 */
    public void testAskingAgainIsARequestAtTheNameAndAddressOfBefore()
            throws Exception {
        firstRound();
        ReviewRequest earlier = (ReviewRequest)
                reviews.askable(now(his)).get(0);
        scratch.run("delete from job where queue = 'mail'");
        ReviewRequest again = reviews.askAgain(helen, now(his),
                                               earlier.getRequestNo());
        assert("nothing asked", again != null);
        assert(again.getRequestNo() != earlier.getRequestNo());
        assertEquals("F. M. Stenton", again.getName());
        assertEquals("F.Stenton@example.org", again.getAddress());
        assertEquals(helen.getPersonNo(), again.getAskedBy());
        assertEquals("asked", again.getStanding());
        assertEquals(2, reviews.ofWork(his.getWorkNo()).size());
        assertEquals(1, letters("review-asked").size());
        assertEquals("F.Stenton@example.org", letter().get("to"));
        // Nothing is awaited of him until he says yes (3.3).
        assert(reviews.awaited(frank, now(his)) == null);
        assert(reviews.answer((String) letter().get("token"), frank, true)
               != null);
        assert(reviews.awaited(frank, now(his)) != null);
    }

    /** 3.2 */
    public void testOnlyAnEarlierReviewerIsAskedAgainAndOnlyByAnEditor()
            throws Exception {
        firstRound();
        int earlier = ((ReviewRequest) reviews.askable(now(his)).get(0))
                .getRequestNo();
        try {
            reviews.askAgain(helen, now(his), 999);
            fail("a request that is none");
        } catch (IllegalArgumentException e) {
            assertEquals(1, reviews.ofWork(his.getWorkNo()).size());
        }
        try {
            reviews.askAgain(miles, now(his), earlier);
            fail("asked by its author");
        } catch (IllegalArgumentException e) {
            assertEquals(1, reviews.ofWork(his.getWorkNo()).size());
        }
        reviews.askAgain(helen, now(his), earlier);
        try {
            reviews.askAgain(helen, now(his), earlier);
            fail("asked twice");
        } catch (IllegalArgumentException e) {
            assertEquals(2, reviews.ofWork(his.getWorkNo()).size());
        }
    }

    /** 4.1, 4.2 */
    public void testTheLetterSaysWhatIsBeingAskedThisTime() throws Exception {
        reviews.ask(helen, his, "Frank Stenton", "F.Stenton@example.org");
        Map first = letter();
        assertEquals("1", String.valueOf(first.get("revision")));
        assertEquals("no", first.get("revised"));
        assertEquals("no", first.get("returning"));
        reviews.answer((String) first.get("token"), frank, true);
        reviews.sign(frank, his, "reject", REPORT, null);
        decided(his, Decision.REVISE);
        revisions.revise(miles, his, revised(), REPLY);
        // Somebody new to the paper.
        reviews.ask(helen, now(his), "Eileen Power", "E.Power@example.org");
        Map fresh = letter();
        assertEquals("2", String.valueOf(fresh.get("revision")));
        assertEquals("yes", fresh.get("revised"));
        assertEquals("no", fresh.get("returning"));
        assertEquals("The Speculative Public, Revised", fresh.get("title"));
        // Somebody who reviewed it before, by the button or by hand.
        reviews.askAgain(helen, now(his), ((ReviewRequest)
                reviews.askable(now(his)).get(0)).getRequestNo());
        Map again = letter();
        assertEquals("yes", again.get("revised"));
        assertEquals("yes", again.get("returning"));
        assertEquals(first.size(), again.size());
    }

    /** 4.1: a proof mended is not a paper revised. */
    public void testAPaperOnlyMendedIsNotCalledRevised() throws Exception {
        typeset(his, Typesetting.FAILED);
        revisions.revise(miles, his, revised(), null);
        reviews.ask(helen, now(his), "Frank Stenton", "F.Stenton@example.org");
        assertEquals("2", String.valueOf(letter().get("revision")));
        assertEquals("no", letter().get("revised"));
        assertEquals("no", letter().get("returning"));
    }
}
