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
 * The withdrawing of papers, against the scratch database.  The
 * section numbers are those of the note doc/withdrawal.txt
 * (WITHDRAW-1).
 */
public class WithdrawalsTest extends TestCase {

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
    private Issues issues;
    private Publications publications;
    private Withdrawals withdrawals;
    private Journal stubbs;
    private Accounts accounts;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;
    private Work hers;

    public WithdrawalsTest(String name) {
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
            issues = new Issues(scratch.database());
            publications = new Publications(scratch.database());
            withdrawals = new Withdrawals(scratch.database());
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
            stubbs = journals.named("stubbs");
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

    /** Typeset, accepted by Helen Cam and passed for press by its author. */
    private void passed(Work work, Account author) {
        typeset(work, Typesetting.TYPESET);
        decided(work, Decision.ACCEPT);
        if (passings.pass(author, now(work), passings.typesetting(
                now(work)).getTypesettingNo()) == null) {
            throw new IllegalStateException("not passed");
        }
    }

    private static final String WHY =
        "Dear Dr Cam,\r\n\r\nI have been offered a place for it in a"
        + " volume of essays.\r\n";

    private static final String WHY_KEPT =
        "Dear Dr Cam,\n\nI have been offered a place for it in a volume"
        + " of essays.";

    private Withdrawal withdrawn(Account author, Work work) {
        Withdrawal withdrawal = withdrawals.withdraw(author, now(work), WHY);
        if (withdrawal == null) {
            throw new IllegalStateException("not withdrawn");
        }
        return withdrawal;
    }

    /** 3.1, 3.2, 3.3 */
    public void testTheAuthorWithdrawsUntilTheProofIsPassedAndThenAsks()
            throws Exception {
        assertEquals("withdraw", withdrawals.occasion(miles, his));
        assert("an editor", withdrawals.occasion(helen, his) == null);
        assert("a stranger", withdrawals.occasion(frank, his) == null);
        assert("nobody", withdrawals.occasion(null, his) == null);
        decided(his, Decision.REJECT);
        assert("rejected", withdrawals.occasion(miles, his) == null);

        decided(hers, Decision.REVISE);
        assertEquals("withdraw", withdrawals.occasion(eileen, hers));
        assert(revisions.revise(eileen, hers,
                paper("Medieval People, Revised", "Eileen Power"), REPLY)
               != null);
        assertEquals("withdraw", withdrawals.occasion(eileen, hers));
        typeset(hers, Typesetting.TYPESET);
        decided(hers, Decision.ACCEPT);
        assertEquals("withdraw", withdrawals.occasion(eileen, hers));
        assert(passings.pass(eileen, now(hers), passings.typesetting(
                now(hers)).getTypesettingNo()) != null);
        assertEquals("ask", withdrawals.occasion(eileen, hers));
        assert("an editor", withdrawals.occasion(helen, hers) == null);
        issues.open(helen, stubbs, null, "2000");
        assert(publications.publish(helen, now(hers)) != null);
        assert("published", withdrawals.occasion(eileen, hers) == null);
        assert(withdrawals.withdraw(eileen, hers, WHY) == null);
        assertEquals(0, rows("op_withdrawal"));
    }

    /** 4.2 */
    public void testTheBoxMustBeTickedAndWhoeverAsksMustSayWhy() {
        assert(withdrawals.objections("withdraw", "yes", "").isEmpty());
        assert(withdrawals.objections("withdraw", "yes", null).isEmpty());
        assert(withdrawals.objections("withdraw", "yes", WHY).isEmpty());
        assert(withdrawals.objections("withdraw", "yes", text(2000))
                          .isEmpty());
        assert(withdrawals.objections("withdraw", null, WHY)
                          .containsKey("agreed"));
        assert(withdrawals.objections("withdraw", "", WHY)
                          .containsKey("agreed"));
        assert(withdrawals.objections("withdraw", "yes", text(2001))
                          .containsKey("words"));
        assert(withdrawals.objections("ask", "yes", WHY).isEmpty());
        assert(withdrawals.objections("ask", "yes", " \r\n")
                          .containsKey("words"));
        assert(withdrawals.objections("ask", null, WHY)
                          .containsKey("agreed"));
    }

    /** 4.3, 8 */
    public void testAWithdrawalTakesEffectAsItIsSigned() throws Exception {
        Withdrawal withdrawal = withdrawals.withdraw(miles, his, WHY);
        assert("not taken", withdrawal != null);
        assertEquals(his.getWorkNo(), withdrawal.getWorkNo());
        assertEquals("withdrawn", withdrawal.getStanding());
        assertEquals("Miles McCarthy", withdrawal.getSignedAs());
        assertEquals(miles.getPersonNo(), withdrawal.getPersonNo());
        assertEquals(1, withdrawal.getRevisionNo());
        assert(withdrawal.getAssertedAt() != null);
        assert(withdrawal.getReleasedBy() == null);
        assertEquals("withdrawal", scratch.found("select kind from"
                + " op_assertion where assertion_no = "
                + withdrawal.getAssertionNo()));
        assertEquals(WHY_KEPT, withdrawals.read(miles, his).getWords());
        assertEquals(Work.WITHDRAWN, now(his).getState());
        assertEquals("withdrawn", lastEvent(his));
        assertEquals(String.valueOf(miles.getPersonNo()), scratch.found(
                "select person_no from op_work_event where sequence ="
                + " (select max(sequence) from op_work_event)"));
        assert(works.disagreements().isEmpty());
        // Once.
        assert(withdrawals.occasion(miles, his) == null);
        assert(withdrawals.withdraw(miles, his, WHY) == null);
        assertEquals(1, rows("op_withdrawal"));
        // Nothing need be said.
        assert(withdrawals.withdraw(eileen, hers, "") != null);
        assertEquals("", withdrawals.read(eileen, hers).getWords());
        assertEquals(Work.WITHDRAWN, now(hers).getState());
    }

    /** 3.3 */
    public void testNobodyButTheAuthorWithdraws() throws Exception {
        assert(withdrawals.withdraw(helen, his, WHY) == null);
        assert(withdrawals.withdraw(frank, his, WHY) == null);
        assert(withdrawals.withdraw(eileen, his, WHY) == null);
        assert(withdrawals.withdraw(null, his, WHY) == null);
        assertEquals(0, rows("op_withdrawal"));
        assertEquals(Work.SUBMITTED, now(his).getState());
        try {
            withdrawals.withdraw(miles, his, text(2001));
            fail("taken");
        } catch (IllegalArgumentException e) {
            assertEquals(0, rows("op_withdrawal"));
        }
    }

    /** 6.1 */
    public void testTheEditorsOfTheWorkAreToldItIsWithdrawn()
            throws Exception {
        withdrawn(miles, his);
        List told = letters();
        // Helen Cam, and not Miles, who is no editor of his own paper.
        assertEquals(1, told.size());
        Map letter = (Map) told.get(0);
        assertEquals("paper-withdrawn", letter.get("message"));
        assertEquals("Helen.Cam@example.ac.uk", letter.get("to"));
        assertEquals("Helen Cam", letter.get("name"));
        assertEquals("Miles McCarthy", letter.get("author"));
        assertEquals("The Stubbs Review", letter.get("journal"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("1999.1/0001", letter.get("handle"));
    }

    private Map to(List letters, String address) {
        for (int i = 0; i < letters.size(); i++) {
            if (address.equals(((Map) letters.get(i)).get("to"))) {
                return (Map) letters.get(i);
            }
        }
        return null;
    }

    /** 6.2 */
    public void testWhoeverIsReviewingItIsTold() throws Exception {
        // Frank Stenton has returned a review, Eileen Power has agreed
        // to write one, and a third has yet to answer.
        agreed(frank, his, "F.Stenton@example.org");
        assert(reviews.sign(frank, his, "accept", REPORT, null) != null);
        agreed(eileen, his, "E.Power@example.org");
        reviews.ask(helen, his, "Maud Clarke", "M.Clarke@example.org");
        scratch.run("delete from job");
        withdrawn(miles, his);
        List told = letters("review-withdrawn");
        assertEquals(3, told.size());
        Map letter = to(told, "F.Stenton@example.org");
        assertEquals("F. M. Stenton", letter.get("name"));
        assertEquals("yes", letter.get("reviewed"));
        assertEquals("The Stubbs Review", letter.get("journal"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("no", to(told, "E.Power@example.org").get("reviewed"));
        letter = to(told, "M.Clarke@example.org");
        assertEquals("Maud Clarke", letter.get("name"));
        assertEquals("no", letter.get("reviewed"));

        // Those whom a decision has released already are not written
        // to again.
        agreed(frank, hers, "F.Stenton@example.org");
        assert(reviews.sign(frank, hers, "revise", REPORT, null) != null);
        decided(hers, Decision.REVISE);
        scratch.run("delete from job");
        withdrawn(eileen, hers);
        assert(letters("review-withdrawn").isEmpty());
        // Her paper has two editors.
        assertEquals(2, letters("paper-withdrawn").size());
    }

    /** 7.1, 7.2 */
    public void testAWithdrawnWorkIsFinished() throws Exception {
        agreed(frank, his, "F.Stenton@example.org");
        agreed(eileen, his, "E.Power@example.org");
        assert(reviews.sign(eileen, his, "accept", REPORT, null) != null);
        reviews.ask(helen, his, "Maud Clarke", "M.Clarke@example.org");
        String token = (String) letter().get("token");
        typeset(his, Typesetting.FAILED);
        assert(reviews.awaited(frank, his) != null);
        assert(reviews.usable(token, null) != null);
        assert(submissions.maySee(frank, his));
        assert(revisions.occasion(miles, his) != null);
        assert(decisions.isOpen(his));
        withdrawn(miles, his);
        Work now = now(his);
        // No review is answered or returned.
        assert("awaited", reviews.awaited(frank, now) == null);
        assert("signed",
               reviews.sign(frank, now, "accept", REPORT, null) == null);
        assert("usable", reviews.usable(token, null) == null);
        assert("answered", reviews.answer(token, helen, true) == null);
        List requests = reviews.ofWork(now.getWorkNo());
        assertEquals(3, requests.size());
        for (int i = 0; i < requests.size(); i++) {
            assert("open", ((ReviewRequest) requests.get(i)).isClosed());
        }
        // Nobody is asked, nothing is decided, nothing is sent again.
        assert("asked", !reviews.objections(now, "Helen Waddell",
                "H.Waddell@example.org").isEmpty());
        assert("open", !decisions.isOpen(now));
        assert("decided",
               decisions.decide(helen, now, "accept", WORDS) == null);
        assert("revised", revisions.occasion(miles, now) == null);
        assert("published", !publications.mayPublish(helen, now));
        // Who had only agreed sees it no longer; who reviewed it, and
        // its author and editors, do.
        assert("seen by one who had agreed", !submissions.maySee(frank, now));
        assert(submissions.maySee(eileen, now));
        assert(submissions.maySee(miles, now));
        assert(submissions.maySee(helen, now));
    }

    /** 3.2, 4.2, 4.4 */
    public void testOnceTheProofIsPassedTheAuthorCanOnlyAsk()
            throws Exception {
        passed(his, miles);
        scratch.run("delete from job");
        try {
            withdrawals.withdraw(miles, now(his), "");
            fail("asked without a word");
        } catch (IllegalArgumentException e) {
            assertEquals(0, rows("op_withdrawal"));
        }
        Withdrawal asked = withdrawals.withdraw(miles, now(his), WHY);
        assert("not taken", asked != null);
        assertEquals("asked", asked.getStanding());
        assert(asked.getReleasedBy() == null);
        // No event of the work, which stays as it was.
        assertEquals(Work.PASSED, now(his).getState());
        assertEquals("passed for press", lastEvent(his));
        assert("published no longer",
               publications.mayPublish(helen, now(his)));
        List told = letters();
        assertEquals(1, told.size());
        Map letter = (Map) told.get(0);
        assertEquals("withdrawal-asked", letter.get("message"));
        assertEquals("Helen.Cam@example.ac.uk", letter.get("to"));
        assertEquals("Helen Cam", letter.get("name"));
        assertEquals("Miles McCarthy", letter.get("author"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("1999.1/0001", letter.get("handle"));
        // Once.
        assert(withdrawals.occasion(miles, now(his)) == null);
        assert(withdrawals.withdraw(miles, now(his), WHY) == null);
        assertEquals(1, rows("op_withdrawal"));
    }

    /** 5.1, 5.2 */
    public void testAnEditorOfTheWorkReleasesAPaperWhoseAuthorAsked()
            throws Exception {
        passed(his, miles);
        assert("unasked", !withdrawals.mayRelease(helen, now(his)));
        assert(withdrawals.release(helen, now(his)) == null);
        withdrawn(miles, his);
        scratch.run("delete from job");
        assert(withdrawals.mayRelease(helen, now(his)));
        assert("by its author", !withdrawals.mayRelease(miles, now(his)));
        assert("by a stranger", !withdrawals.mayRelease(frank, now(his)));
        assert("by nobody", !withdrawals.mayRelease(null, now(his)));
        assert(withdrawals.release(miles, now(his)) == null);
        assert(withdrawals.release(null, now(his)) == null);
        assertEquals(0, rows("op_release"));
        Withdrawal released = withdrawals.release(helen, now(his));
        assert("not released", released != null);
        assertEquals("withdrawn", released.getStanding());
        assertEquals(new Integer(helen.getPersonNo()),
                     released.getReleasedBy());
        assertEquals("Helen Cam", released.getReleasedAs());
        assert(released.getReleasedAt() != null);
        assertEquals(Work.WITHDRAWN, now(his).getState());
        assertEquals("withdrawn", lastEvent(his));
        assertEquals(String.valueOf(helen.getPersonNo()), scratch.found(
                "select person_no from op_work_event where sequence ="
                + " (select max(sequence) from op_work_event)"));
        assert(works.disagreements().isEmpty());
        List told = letters();
        assertEquals(1, told.size());
        Map letter = (Map) told.get(0);
        assertEquals("paper-released", letter.get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter.get("to"));
        assertEquals("Miles McCarthy", letter.get("name"));
        assertEquals("Helen Cam", letter.get("editor"));
        assertEquals("The Stubbs Review", letter.get("journal"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("1999.1/0001", letter.get("handle"));
        // Once, and it is not published after.
        assert(!withdrawals.mayRelease(helen, now(his)));
        assert(withdrawals.release(helen, now(his)) == null);
        assertEquals(1, rows("op_release"));
        assert(!publications.mayPublish(helen, now(his)));
    }

    /** 5.3 */
    public void testAnEditorWhoPublishesInsteadHasAnswered()
            throws Exception {
        passed(his, miles);
        withdrawn(miles, his);
        issues.open(helen, stubbs, null, "2000");
        assert(publications.publish(helen, now(his)) != null);
        assertEquals(Work.PUBLISHED, now(his).getState());
        assert(!withdrawals.mayRelease(helen, now(his)));
        assert(withdrawals.release(helen, now(his)) == null);
        assertEquals("asked",
                     withdrawals.read(miles, now(his)).getStanding());
        assertEquals(0, rows("op_release"));
    }

    /** 4.5 */
    public void testAWithdrawalIsReadByTheAuthorAndTheEditorsOfTheWork()
            throws Exception {
        assert(withdrawals.read(miles, his) == null);
        agreed(frank, his, "F.Stenton@example.org");
        assert(reviews.sign(frank, his, "accept", REPORT, null) != null);
        withdrawn(miles, his);
        assertEquals(WHY_KEPT, withdrawals.read(miles, his).getWords());
        assertEquals(WHY_KEPT, withdrawals.read(helen, his).getWords());
        assert("by its reviewer", withdrawals.read(frank, his) == null);
        assert("by a stranger", withdrawals.read(eileen, his) == null);
        assert("by nobody", withdrawals.read(null, his) == null);
        assert(withdrawals.read(eileen, hers) == null);
    }

    /** 8 */
    public void testWithdrawalsAndReleasesAreNeverChanged()
            throws Exception {
        passed(his, miles);
        withdrawn(miles, his);
        assert(withdrawals.release(helen, now(his)) != null);
        String[] changes = {
            "update op_withdrawal set effect = 'withdrawn'",
            "delete from op_withdrawal",
            "update op_release set released_by = 1",
            "delete from op_release",
            // A second of one work, and one that is neither.
            "insert into op_withdrawal values (99, " + his.getWorkNo()
            + ", 'asked')",
            "insert into op_withdrawal values (99, 99, 'perhaps')",
            "insert into op_release values (99, " + his.getWorkNo()
            + ", 1, 'now')",
        };
        for (int i = 0; i < changes.length; i++) {
            try {
                scratch.run(changes[i]);
                fail("done: " + changes[i]);
            } catch (SQLException e) {
                assertEquals(1, rows("op_withdrawal"));
                assertEquals(1, rows("op_release"));
            }
        }
    }
}
