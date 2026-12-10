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
 * Final copy and passing for press, against the scratch database.
 * The section numbers are those of the note doc/press.txt (PRESS-1).
 */
public class PassingsTest extends TestCase {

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
    private Passings passings;
    private Accounts accounts;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;
    private Work hers;

    public PassingsTest(String name) {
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
            passings = new Passings(scratch.database());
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

    /** The number of the proof of Miles's paper as it now is. */
    private int proof() {
        return passings.typesetting(now(his)).getTypesettingNo();
    }

    /** Accepted by Helen Cam, and typeset. */
    private void accepted() {
        typeset(his, Typesetting.TYPESET);
        decided(his, Decision.ACCEPT);
    }

    /** 3.1 */
    public void testAFinalCopyIsTakenFromTheSubmitterOfAnAcceptedPaper()
            throws Exception {
        typeset(his, Typesetting.TYPESET);
        assert("before any decision", revisions.occasion(miles, his) == null);
        decided(his, Decision.ACCEPT);
        assertEquals(Revisions.FINAL, revisions.occasion(miles, now(his)));
        assert("from an editor",
               revisions.occasion(helen, now(his)) == null);
        assert("from a stranger",
               revisions.occasion(frank, now(his)) == null);
        assert("from nobody", revisions.occasion(null, now(his)) == null);
        decided(hers, Decision.REJECT);
        assert("of a paper rejected",
               revisions.occasion(eileen, now(hers)) == null);
        assert("no reply is wanted with it",
               revisions.objections(Revisions.FINAL, null).isEmpty());
    }

    /** 3.2, 3.3, 3.4 */
    public void testAFinalCopyIsTheNextRevisionOfAWorkStillAccepted()
            throws Exception {
        accepted();
        scratch.run("delete from job");
        Work sent = revisions.revise(miles, now(his), revised(), null);
        assert("not taken", sent != null);
        assertEquals(2, sent.getRevisions().size());
        assertEquals(Work.ACCEPTED, sent.getState());
        assertEquals("revised", lastEvent(his));
        assertEquals(0, rows("op_reply"));
        Map job = ObjectLiteral.read(scratch.found(
                "select body from job where queue = 'typeset'"));
        assertEquals("2", String.valueOf(job.get("revision")));
        assertEquals(1, letters("revision-received").size());
        assertEquals("final", ((Map) letters("revision-received").get(0))
                              .get("occasion"));
        List arrived = letters("revision-arrived");
        assertEquals(1, arrived.size());
        assertEquals("Helen.Cam@example.ac.uk",
                     ((Map) arrived.get(0)).get("to"));
        assertEquals("final", ((Map) arrived.get(0)).get("occasion"));
        // No decision is made on it (3.3).
        assert("open again", !decisions.isOpen(now(his)));
        assert(decisions.decide(helen, now(his), Decision.REJECT, WORDS)
               == null);
        // And another may follow (3.4).
        assertEquals(Revisions.FINAL, revisions.occasion(miles, now(his)));
        assert(revisions.revise(miles, now(his), revised(), null) != null);
        assertEquals(3, revisionsOf(his));
    }

    /** 4.1 */
    public void testTheTermsAreATextThatALetterCouldCarry() throws Exception {
        String terms = Passings.terms();
        assert("no terms", terms.length() > 0);
        assert(terms.indexOf("The copyright in it is theirs") >= 0);
        assert(terms.indexOf("cannot be taken back") >= 0);
        assert(terms.indexOf("every reader leave to copy") >= 0);
        assert(terms.indexOf("is not altered") >= 0);
        // WITHHOLD-1, 1.
        assert(terms.indexOf("unless the law requires it") >= 0);
        // RETRACT-1, 1.
        assert(terms.indexOf("that its editors retract it") >= 0);
        assert(terms.indexOf("every author of it has agreed") >= 0);
        StringTokenizer lines = new StringTokenizer(terms, "\n");
        while (lines.hasMoreTokens()) {
            String line = lines.nextToken();
            assert(line, line.length() <= 72);
            for (int i = 0; i < line.length(); i++) {
                assert(line, line.charAt(i) >= ' ' && line.charAt(i) < 127);
            }
        }
        assertEquals("kept as it is", terms, Reviews.kept(terms));
    }

    /** 5.1 */
    public void testAPassingIsAwaitedOfTheSubmitterOfAnAcceptedPaper()
            throws Exception {
        typeset(his, Typesetting.TYPESET);
        assert("before it is accepted", !passings.awaited(miles, his));
        decided(his, Decision.ACCEPT);
        assert("not of its author", passings.awaited(miles, now(his)));
        assert("of an editor", !passings.awaited(helen, now(his)));
        assert("of a stranger", !passings.awaited(frank, now(his)));
        assert("of nobody", !passings.awaited(null, now(his)));
        decided(hers, Decision.REJECT);
        assert("of a paper rejected", !passings.awaited(eileen, now(hers)));
    }

    /** 5.3 */
    public void testTheBoxMustBeTicked() {
        assert(passings.objections(null).containsKey("agreed"));
        assert(passings.objections("").containsKey("agreed"));
        assert(passings.objections("no").containsKey("agreed"));
        assert(passings.objections("yes").isEmpty());
    }

    /** 5.5 */
    public void testAPaperIsPassedWithItsProofOnTheTerms() throws Exception {
        accepted();
        scratch.run("delete from job");
        int proof = proof();
        Passing passing = passings.pass(miles, now(his), proof);
        assert("not passed", passing != null);
        assert(passing.getAssertionNo() > 0);
        assertEquals(his.getWorkNo(), passing.getWorkNo());
        assertEquals(1, passing.getRevisionNo());
        assertEquals(proof, passing.getTypesettingNo());
        assertEquals(miles.getPersonNo(), passing.getPersonNo());
        assertEquals("Miles McCarthy", passing.getSignedAs());
        assert(passing.getAssertedAt() != null);
        assertEquals("passing", scratch.found(
                "select kind from op_assertion where assertion_no = "
                + passing.getAssertionNo()));
        assertEquals(Work.PASSED, now(his).getState());
        assertEquals("passed for press", lastEvent(his));
        assertEquals(String.valueOf(miles.getPersonNo()), scratch.found(
                "select person_no from op_work_event where sequence ="
                + " (select max(sequence) from op_work_event)"));
        assert(works.disagreements().isEmpty());
        // The terms as they were signed (4.2).
        assertEquals(Passings.terms(),
                     passings.read(miles, now(his)).getWords());
    }

    /** 5.5 */
    public void testTheEditorsOfTheWorkAreToldItIsPassed() throws Exception {
        accepted();
        scratch.run("delete from job");
        passings.pass(miles, now(his), proof());
        List told = letters();
        assertEquals(1, told.size());
        Map letter = (Map) told.get(0);
        assertEquals("passed-for-press", letter.get("message"));
        assertEquals("Helen.Cam@example.ac.uk", letter.get("to"));
        assertEquals("Helen Cam", letter.get("name"));
        assertEquals("Miles McCarthy", letter.get("author"));
        assertEquals("The Stubbs Review", letter.get("journal"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("1999.1/0001", letter.get("handle"));
        assertEquals("1", String.valueOf(letter.get("revision")));
    }

    /** 5.2, 5.4 */
    public void testNothingIsPassedWithoutItsProof() throws Exception {
        decided(his, Decision.ACCEPT);
        assert("a typesetting", passings.typesetting(now(his)) == null);
        assert(passings.pass(miles, now(his), 1) == null);
        typeset(his, Typesetting.FAILED);
        int failed = proof();
        assertEquals(Typesetting.FAILED,
                     passings.typesetting(now(his)).getOutcome());
        assert("a failure passed",
               passings.pass(miles, now(his), failed) == null);
        typeset(his, Typesetting.TYPESET);
        int good = proof();
        assert(good != failed);
        assert("the one before passed",
               passings.pass(miles, now(his), failed) == null);
        assert("one not made yet passed",
               passings.pass(miles, now(his), good + 1) == null);
        // A final copy sent since: its proof is another (5.4).
        revisions.revise(miles, now(his), revised(), null);
        assert("no proof yet", passings.typesetting(now(his)) == null);
        assert("the proof of the revision before passed",
               passings.pass(miles, now(his), good) == null);
        assertEquals(Work.ACCEPTED, now(his).getState());
        assertEquals(0, rows("op_passing"));
        typeset(his, Typesetting.TYPESET);
        Passing passing = passings.pass(miles, now(his), proof());
        assertEquals(2, passing.getRevisionNo());
    }

    /** 5.1, 5.6, 3.1, 3.3 */
    public void testAPaperIsPassedOnceAndByItsSubmitterAlone()
            throws Exception {
        accepted();
        int proof = proof();
        assert("by an editor", passings.pass(helen, now(his), proof) == null);
        assert("by a stranger", passings.pass(frank, now(his), proof) == null);
        assert("by nobody", passings.pass(null, now(his), proof) == null);
        assert(passings.ofWork(his.getWorkNo()) == null);
        assert(passings.pass(miles, now(his), proof) != null);
        assert("twice", passings.pass(miles, now(his), proof) == null);
        assertEquals(1, rows("op_passing"));
        assert("still awaited", !passings.awaited(miles, now(his)));
        // No final copy after it, and no decision.
        assert(revisions.occasion(miles, now(his)) == null);
        assert(revisions.revise(miles, now(his), revised(), null) == null);
        assertEquals(1, revisionsOf(his));
        assert("open", !decisions.isOpen(now(his)));
        assert(decisions.decide(helen, now(his), Decision.REJECT, WORDS)
               == null);
    }

    /** 5.6, 7 */
    public void testAPassingIsNeverChangedOrRemoved() throws Exception {
        accepted();
        passings.pass(miles, now(his), proof());
        try {
            scratch.run("update op_passing set typesetting_no = 0");
            fail("changed");
        } catch (SQLException e) {
            // As it should be.
        }
        try {
            scratch.run("delete from op_passing");
            fail("removed");
        } catch (SQLException e) {
            assertEquals(1, rows("op_passing"));
        }
    }

    /** 6.1, 6.2 */
    public void testAPassingIsReadByTheAuthorAndTheEditorsOfTheWork()
            throws Exception {
        accepted();
        assert("before it is passed", passings.read(miles, now(his)) == null);
        int proof = proof();
        passings.pass(miles, now(his), proof);
        Passing read = passings.read(helen, now(his));
        assert("not for an editor", read != null);
        assertEquals("Miles McCarthy", read.getSignedAs());
        assertEquals(proof, read.getTypesettingNo());
        assertEquals(Passings.terms(), read.getWords());
        assertEquals("paper.pdf", read.getProof());
        assertEquals(new Integer(3), read.getPages());
        assert("not for its author", passings.read(miles, now(his)) != null);
        assert("for a stranger", passings.read(frank, now(his)) == null);
        assert("for another author", passings.read(eileen, now(his)) == null);
        assert("for nobody", passings.read(null, now(his)) == null);
        Passing listed = passings.ofWork(his.getWorkNo());
        assertEquals(read.getAssertionNo(), listed.getAssertionNo());
        assert("words", listed.getWords() == null);
    }
}
