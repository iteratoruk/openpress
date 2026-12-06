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
 * Revised papers and their replies, against the scratch database.
 * The section numbers are those of the note doc/revision.txt
 * (REVISE-1).
 */
public class RevisionsTest extends TestCase {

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
    private Accounts accounts;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;
    private Work hers;

    public RevisionsTest(String name) {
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

    /** 3.1, 3.2, 3.4 */
    public void testARevisedPaperIsTakenFromTheAuthorWhenTheEditorsAsk()
            throws Exception {
        assert("when new", revisions.occasion(miles, his) == null);
        typeset(his, Typesetting.TYPESET);
        assert("when typeset", revisions.occasion(miles, his) == null);
        decided(his, Decision.REVISE);
        assertEquals("decision", revisions.occasion(miles, his));
        assert("from an editor", revisions.occasion(helen, his) == null);
        assert("from another", revisions.occasion(frank, his) == null);
        assert("from nobody", revisions.occasion(null, his) == null);
        decided(hers, Decision.REJECT);
        assert("when rejected", revisions.occasion(eileen, hers) == null);
    }

    /** 3.3 */
    public void testAPaperWhoseProofFailedMayBeMended() throws Exception {
        typeset(his, Typesetting.FAILED);
        assertEquals("proof", revisions.occasion(miles, his));
        assert("by an editor", revisions.occasion(helen, his) == null);
        // Typeset again, from the shell, and this time it worked.
        typeset(his, Typesetting.TYPESET);
        assert("once typeset", revisions.occasion(miles, his) == null);
        typeset(hers, Typesetting.FAILED);
        decided(hers, Decision.REJECT);
        assert("when rejected", revisions.occasion(eileen, hers) == null);
    }

    /** 3.3 */
    public void testAnsweringADecisionComesBeforeMendingAProof()
            throws Exception {
        typeset(his, Typesetting.FAILED);
        decided(his, Decision.REVISE);
        assertEquals("decision", revisions.occasion(miles, his));
    }

    /** 4.4 */
    public void testWhatIsWrongWithAReplyIsSaid() throws Exception {
        assert(revisions.objections("decision", REPLY).isEmpty());
        assert(revisions.objections("decision", text(10000)).isEmpty());
        assertEquals(1, revisions.objections("decision", null).size());
        assert(revisions.objections("decision", " \r\n ")
                       .containsKey("reply"));
        String words = (String) revisions.objections("decision",
                text(10001)).get("reply");
        assert(words, words != null && words.indexOf("10001") > 0);
        // A proof is mended without one.
        assert(revisions.objections("proof", null).isEmpty());
    }

    /** 5.1 */
    public void testAPaperThatAnswersADecisionIsStoredWithItsReply()
            throws Exception {
        int decision = decided(his, Decision.REVISE);
        scratch.run("delete from job");
        Work stored = revisions.revise(miles, his, revised(), REPLY);
        assert("nothing taken", stored != null);
        assertEquals(2, stored.getRevisions().size());
        assertEquals("revised", stored.getState());
        assertEquals("revised", now(his).getState());
        assertEquals("revised", lastEvent(his));
        assertEquals(String.valueOf(miles.getPersonNo()), scratch.found(
                "select person_no from op_work_event where event = 'revised'"));
        assertEquals("The Speculative Public, Revised",
                     submissions.ofWork(his.getWorkNo()).getTitle());
        assert(works.disagreements().toString(),
               works.disagreements().isEmpty());

        assertEquals(1, rows("op_reply"));
        String number = scratch.found("select assertion_no from op_reply");
        assertEquals(String.valueOf(decision),
                     scratch.found("select decision_no from op_reply"));
        String where = " from op_assertion where assertion_no = " + number;
        assertEquals("reply", scratch.found("select kind" + where));
        assertEquals("2", scratch.found("select revision_no" + where));
        assertEquals(String.valueOf(miles.getPersonNo()),
                     scratch.found("select person_no" + where));
        assertEquals("Miles McCarthy",
                     scratch.found("select signed_as" + where));
        assertEquals(REPLY_KEPT, revisions.read(miles, his,
                Integer.parseInt(number)).getWords());

        // The new revision is to be typeset.
        Map job = (Map) ObjectLiteral.read(scratch.found(
                "select body from job where queue = 'typeset'"));
        assertEquals("1999.1/0001", job.get("work"));
        assertEquals("2", String.valueOf(job.get("revision")));
    }

    /** 5.1 */
    public void testAMendedProofLeavesTheStateAndHasNoReply()
            throws Exception {
        typeset(his, Typesetting.FAILED);
        scratch.run("delete from job");
        Work stored = revisions.revise(miles, his, revised(), null);
        assert("nothing taken", stored != null);
        assertEquals(2, stored.getRevisions().size());
        assertEquals("submitted", now(his).getState());
        assertEquals("revised", lastEvent(his));
        assertEquals(String.valueOf(miles.getPersonNo()), scratch.found(
                "select person_no from op_work_event where event = 'revised'"));
        assertEquals(0, rows("op_reply"));
        assertEquals(0, rows("op_assertion"));
        assertEquals(1, Integer.parseInt(scratch.found(
                "select count(*) from job where queue = 'typeset'")));
        // Revision 2 waits to be typeset: there is nothing to mend.
        assert(revisions.occasion(miles, his) == null);
        assert(works.disagreements().isEmpty());
    }

    /** 3.4, 5.2 */
    public void testNothingIsTakenWhenNoneWouldBe() throws Exception {
        assert("when new",
               revisions.revise(miles, his, revised(), REPLY) == null);
        int decision = decided(his, Decision.REVISE);
        assert("from an editor",
               revisions.revise(helen, his, revised(), REPLY) == null);
        assert("from nobody",
               revisions.revise(null, his, revised(), REPLY) == null);
        assertEquals(1, revisionsOf(his));
        assert(revisions.revise(miles, his, revised(), REPLY) != null);
        assert("a second time",
               revisions.revise(miles, his, revised(), REPLY) == null);
        assertEquals(2, revisionsOf(his));
        assertEquals(1, rows("op_reply"));
        // And the database would not have a second reply to it.
        try {
            scratch.run("insert into op_reply (assertion_no, decision_no)"
                        + " values (999, " + decision + ")");
            fail("a second reply to one decision");
        } catch (SQLException e) {
            assertEquals(1, rows("op_reply"));
        }
    }

    /** 4.4, 5.1 */
    public void testAPaperWithoutTheReplyAskedForIsNotTaken()
            throws Exception {
        decided(his, Decision.REVISE);
        try {
            revisions.revise(miles, his, revised(), " ");
            fail("taken without a reply");
        } catch (IllegalArgumentException e) {
            assertEquals(1, revisionsOf(his));
            assertEquals("awaiting revision", now(his).getState());
        }
    }

    /** 5.3 */
    public void testAReplyIsNeverChangedOrRemoved() throws Exception {
        decided(his, Decision.REVISE);
        revisions.revise(miles, his, revised(), REPLY);
        try {
            scratch.run("update op_reply set decision_no = 0");
            fail("changed");
        } catch (SQLException e) {
            // As it should be.
        }
        try {
            scratch.run("delete from op_reply");
            fail("removed");
        } catch (SQLException e) {
            assertEquals(1, rows("op_reply"));
        }
    }

    /** 5.4 */
    public void testTheAuthorAndTheEditorsOfTheWorkAreWrittenTo()
            throws Exception {
        decided(his, Decision.REVISE);
        scratch.run("delete from job where queue = 'mail'");
        revisions.revise(miles, his, revised(), REPLY);
        String reply = scratch.found("select assertion_no from op_reply");
        assertEquals(2, letters().size());
        Map received = (Map) letters("revision-received").get(0);
        assertEquals("Miles.McCarthy@example.ac.uk", received.get("to"));
        assertEquals("Miles McCarthy", received.get("name"));
        assertEquals("The Stubbs Review", received.get("journal"));
        assertEquals("The Speculative Public, Revised",
                     received.get("title"));
        assertEquals("1999.1/0001", received.get("handle"));
        assertEquals("2", String.valueOf(received.get("revision")));
        assertEquals("decision", received.get("occasion"));
        assertEquals(8, received.size());
        // Miles is an editor of the journal, but not of his own paper.
        Map arrived = (Map) letters("revision-arrived").get(0);
        assertEquals("Helen.Cam@example.ac.uk", arrived.get("to"));
        assertEquals("Helen Cam", arrived.get("name"));
        assertEquals("Miles McCarthy", arrived.get("submitter"));
        assertEquals("The Stubbs Review", arrived.get("journal"));
        assertEquals("The Speculative Public, Revised", arrived.get("title"));
        assertEquals("1999.1/0001", arrived.get("handle"));
        assertEquals("2", String.valueOf(arrived.get("revision")));
        assertEquals("decision", arrived.get("occasion"));
        assertEquals(reply, String.valueOf(arrived.get("reply")));
        // And nothing of what the reply says.
        assertEquals(10, arrived.size());
    }

    /** 5.4 */
    public void testAMendedProofIsToldToEveryEditorOfTheWork()
            throws Exception {
        typeset(hers, Typesetting.FAILED);
        scratch.run("delete from job where queue = 'mail'");
        revisions.revise(eileen, hers, paper("Medieval People",
                                             "Eileen Power"), null);
        assertEquals(3, letters().size());
        Map received = (Map) letters("revision-received").get(0);
        assertEquals("Eileen.Power@example.ac.uk", received.get("to"));
        assertEquals("proof", received.get("occasion"));
        List arrived = letters("revision-arrived");
        assertEquals(2, arrived.size());
        for (int i = 0; i < arrived.size(); i++) {
            Map letter = (Map) arrived.get(i);
            assertEquals("proof", letter.get("occasion"));
            assertEquals("Eileen Power", letter.get("submitter"));
            assert("a reply that is none", !letter.containsKey("reply"));
            assertEquals(9, letter.size());
        }
    }

    /** 6.1 */
    public void testTheRevisedPaperIsOpenForADecisionAndForReviews()
            throws Exception {
        decided(his, Decision.REVISE);
        assert(!decisions.isOpen(his));
        revisions.revise(miles, his, revised(), REPLY);
        assert("not open again", decisions.isOpen(his));
        assert(reviews.objections(his, "Frank Stenton",
                                  "F.Stenton@example.org").isEmpty());
        Decision second = decisions.decide(helen, now(his), Decision.ACCEPT,
                                           WORDS);
        assertEquals(2, second.getRevisionNo());
        assertEquals("accepted", now(his).getState());
        // What is taken of an accepted paper is its final copy
        // (PRESS-1, 3.1).
        assertEquals("final", revisions.occasion(miles, his));
    }

    /** 6.2; DECISION-1, 5.6, 7.3 */
    public void testSomebodyAskedBeforeMayBeAskedAgain() throws Exception {
        agreed();
        reviews.sign(frank, his, "revise", REPORT, null);
        // And somebody who never answered.
        reviews.ask(helen, his, "George Boole", "G.Boole@example.org");
        decided(his, Decision.REVISE);
        revisions.revise(miles, his, revised(), REPLY);
        assert(reviews.objections(his, "George Boole",
                                  "G.Boole@example.org").isEmpty());
        assert(reviews.objections(his, "F. M. Stenton",
                                  "F.Stenton@example.org").isEmpty());
        agreed();
        assertEquals(1, reviews.ofReviewer(frank.getPersonNo()).size());
        assert("no second review awaited",
               reviews.awaited(frank, now(his)) != null);
        Review again = reviews.sign(frank, now(his), "accept",
                                    "It adds up now.", null);
        assertEquals(2, again.getRevisionNo());
        assertEquals(again.getAssertionNo(),
                     reviews.returnedBy(frank, his).getAssertionNo());
        scratch.run("delete from job where queue = 'mail'");
        Decision second = decisions.decide(helen, now(his), Decision.ACCEPT,
                                           WORDS);
        // Only the report on the revised paper goes with this one.
        assertEquals(1, second.getReports().size());
        assertEquals("It adds up now.", second.getReports().get(0));
        assertEquals(1, letters("decision-reviewer").size());
    }

    /** 7.2, 7.3 */
    public void testAReplyIsReadByTheEditorsOfTheWorkAndItsAuthor()
            throws Exception {
        agreed();
        reviews.sign(frank, his, "revise", REPORT, null);
        int decision = decided(his, Decision.REVISE);
        revisions.revise(miles, his, revised(), REPLY);
        int number = Integer.parseInt(scratch.found(
                "select assertion_no from op_reply"));
        Reply reply = revisions.read(helen, his, number);
        assert("not for the editor", reply != null);
        assertEquals(number, reply.getAssertionNo());
        assertEquals(decision, reply.getDecisionNo());
        assertEquals(2, reply.getRevisionNo());
        assertEquals("Miles McCarthy", reply.getSignedAs());
        assert(reply.getAssertedAt() != null);
        assertEquals(REPLY_KEPT, reply.getWords());
        assert("not for the author",
               revisions.read(miles, his, number) != null);
        assert("for a reviewer", revisions.read(frank, his, number) == null);
        assert("for another", revisions.read(eileen, his, number) == null);
        assert("for nobody", revisions.read(null, his, number) == null);
        assert("a decision", revisions.read(helen, his, decision) == null);
        assert("of another work",
               revisions.read(helen, hers, number) == null);
    }

    /** 7.4 */
    public void testTheRepliesOfAWorkAreListedTheEarliestFirst()
            throws Exception {
        assert(revisions.ofWork(his.getWorkNo()).isEmpty());
        decided(his, Decision.REVISE);
        revisions.revise(miles, his, revised(), REPLY);
        decisions.decide(helen, now(his), Decision.REVISE, WORDS);
        revisions.revise(miles, now(his), revised(), "Done.");
        List replies = revisions.ofWork(his.getWorkNo());
        assertEquals(2, replies.size());
        Reply first = (Reply) replies.get(0);
        Reply second = (Reply) replies.get(1);
        assertEquals(2, first.getRevisionNo());
        assertEquals(3, second.getRevisionNo());
        assert(first.getAssertionNo() < second.getAssertionNo());
        assertEquals("Miles McCarthy", second.getSignedAs());
        assert(revisions.ofWork(hers.getWorkNo()).isEmpty());
    }

    /** 8.1, 8.2 */
    public void testWhoeverReturnedAReviewStillSeesThePaper()
            throws Exception {
        agreed();
        agreed(eileen, his, "E.Power@example.org");
        reviews.sign(frank, his, "revise", REPORT, null);
        assert(submissions.maySee(frank, his));
        assert(submissions.maySee(eileen, his));
        assertEquals(1, reviews.ofReviewer(eileen.getPersonNo()).size());
        decided(his, Decision.REVISE);
        assert("who reported", submissions.maySee(frank, his));
        assert("who was told no review was needed",
               !submissions.maySee(eileen, his));
        assertEquals(1, reviews.ofReviewer(frank.getPersonNo()).size());
        assertEquals(0, reviews.ofReviewer(eileen.getPersonNo()).size());
        revisions.revise(miles, his, revised(), REPLY);
        assert("the sequel", submissions.maySee(frank, now(his)));
        assert(!submissions.maySee(eileen, now(his)));
        // Asked again, and agreeing, she sees it again.
        agreed(eileen, his, "E.Power@example.org");
        assert(submissions.maySee(eileen, now(his)));
        assertEquals(1, reviews.ofReviewer(eileen.getPersonNo()).size());
    }
}
