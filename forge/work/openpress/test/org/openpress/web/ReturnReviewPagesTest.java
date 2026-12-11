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
package org.openpress.web;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.bind.Binder;
import com.iterator.commons.literal.ObjectLiteral;
import com.iterator.sql.PostgresConverters;
import com.iterator.template.Templates;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Review;
import org.openpress.journal.Reviews;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The pages on which a reviewer writes and signs a review, and on
 * which it is read.  The section numbers are those of the note
 * doc/review-2.txt (REVIEW-2).
 */
public class ReturnReviewPagesTest extends TestCase {

    private static final String WORK = "/works/1999.1/0001";

    private static final String REPORT =
        "This is a *careful* paper.\r\n\r\nIts second table does not"
        + " add up.";

    private Scratch scratch;
    private Reviews reviews;
    private Works works;
    private WriteReview writeReview;
    private ShowReview showReview;
    private AskReviewers askReviewers;
    private ShowWork showWork;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;

    public ReturnReviewPagesTest(String name) {
        super(name);
    }

    /**
     * The Stubbs Review, edited by Miles McCarthy and Helen Cam, and
     * a paper of his, 1999.1/0001, which Frank Stenton and Eileen
     * Power have each agreed to review at Helen's asking.
     */
    protected void setUp() {
        try {
            scratch = new Scratch();
            Accounts accounts = new Accounts(scratch.database(), 259200);
            Journals journals = new Journals(scratch.database());
            works = new Works(scratch.database(),
                              new FileStore(scratch.root()), "1999.1");
            Submissions submissions = new Submissions(scratch.database(),
                                                      works);
            reviews = new Reviews(scratch.database(), 2592000);
            Templates templates = new Templates(new File(
                    System.getProperty("module.directory"),
                    "web/WEB-INF/templates"),
                    new Binder(PostgresConverters.registry()));
            writeReview = new WriteReview(works, reviews,
                    new org.openpress.journal.Rounds(scratch.database()), accounts,
                                          templates);
            showReview = new ShowReview(works, reviews, accounts, templates);
            askReviewers = new AskReviewers(works, reviews,
                    new org.openpress.journal.Decisions(scratch.database()), accounts, templates);
            showWork = new ShowWork(works, submissions, reviews,
                    new org.openpress.journal.Decisions(scratch.database()),
                    new org.openpress.journal.Revisions(scratch.database(), works),
                    new org.openpress.journal.Rounds(scratch.database()),
                    new org.openpress.journal.Publications(scratch.database()), new org.openpress.journal.Corrections(scratch.database()),
                    new org.openpress.journal.Withdrawals(scratch.database()),
                    new org.openpress.journal.Retractions(scratch.database()),
                    new org.openpress.journal.Withholdings(scratch.database()),
                    new org.openpress.citation.Citations(scratch.database()),
                    new org.openpress.identity.Identities(scratch.database(),
                            "1999.2"),
                    accounts,
                    new Typesettings(scratch.database(), works), templates);
            journals.found("stubbs", "The Stubbs Review");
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
            Manuscript manuscript = new Manuscript();
            manuscript.setTitle("The Speculative Public");
            manuscript.setAbstract("Who bought railway shares in 1845.");
            manuscript.addAuthor("Miles McCarthy", "Wolfson College");
            manuscript.addFile("manias.tex", scratch.written("manias.tex",
                    "\\documentclass{article}\n"));
            his = submissions.submit(miles, "stubbs", manuscript);
            agreed(frank, "F. M. Stenton", "F.Stenton@example.org");
            agreed(eileen, "Eileen Power", "E.Power@example.org");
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

    private void agreed(Account who, String name,
                        String address) throws Exception {
        reviews.ask(helen, his, name, address);
        String token = (String) ObjectLiteral.read(scratch.found(
                "select body from job where sequence ="
                + " (select max(sequence) from job)")).get("token");
        if (reviews.answer(token, who, true) == null) {
            throw new IllegalStateException("could not agree");
        }
    }

    private static Map fields(String[] pairs) {
        Map fields = new HashMap();
        for (int i = 0; i < pairs.length; i += 2) {
            fields.put(pairs[i], pairs[i + 1]);
        }
        return fields;
    }

    /** A browser signed in to the account, or to none, at his paper. */
    private static Request browser(Account by, String method, String path,
                                   String number) {
        Request browser = new Request("r", method, path, null);
        if (by != null) {
            SignedIn.signIn(browser.beginSession(), by);
        }
        return browser.with(fields(new String[] {
                "prefix", "1999.1", "number", number }));
    }

    /** The value of a hidden field of a page; null if it has none. */
    private static String hidden(Response page, String name) {
        String mark = "name=\"" + name + "\" value=\"";
        int at = page.getText().indexOf(mark);
        if (at < 0) {
            return null;
        }
        return page.getText().substring(at + mark.length(),
                page.getText().indexOf('"', at + mark.length()));
    }

    /** The page for writing a review, asked for. */
    private Response writing(Account by, String number) throws Exception {
        return writeReview.answer(browser(by, "GET", WORK + "/review",
                                          number));
    }

    /** Frank Stenton's browser, about to send the form. */
    private Request franks() {
        return browser(frank, "POST", WORK + "/review", "0001");
    }

    /**
     * The form sent with one of its two buttons and the token of the
     * page it was on.
     *
     * @param shown the hidden field "shown"; null for none
     */
    private Response sent(Request browser, String button,
                          String recommendation, String report, String note,
                          String shown) throws Exception {
        Map sent = fields(new String[] {
                "token", hidden(writeReview.answer(browser), "token"),
                button, "pressed" });
        if (recommendation != null) {
            sent.put("recommendation", recommendation);
        }
        sent.put("report", report);
        sent.put("note", note);
        if (shown != null) {
            sent.put("shown", shown);
        }
        return writeReview.answer(browser.with(sent));
    }

    private Response review(Account by, String number) throws Exception {
        Request browser = browser(by, "GET", WORK + "/reviews/" + number,
                                  "0001");
        return showReview.answer(browser.with(fields(new String[] {
                "review", number })));
    }

    private Response work(Account by) {
        return showWork.answer(browser(by, "GET", WORK, "0001"));
    }

    /** Frank Stenton's review, signed; its number. */
    private String signed() {
        return String.valueOf(reviews.sign(frank, his, "revise", REPORT,
                "I know the author.").getAssertionNo());
    }

    private int rows(String table) throws Exception {
        return Integer.parseInt(scratch.found("select count(*) from " + table));
    }

    private void assertShows(Response response, String text) {
        assert("no \"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) >= 0);
    }

    private void assertHides(Response response, String text) {
        assert("\"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) < 0);
    }

    private void assertNotFound(Response response) {
        assertEquals(404, response.getStatus());
        assertEquals(Response.notFound().getText(), response.getText());
    }

    private void assertSendsTo(String address, Response response) {
        assertEquals(302, response.getStatus());
        assertEquals(address, response.getHeaders().get("Location"));
    }

    /** 3.2 */
    public void testThePageIsForWhoeverAgreedToReview() throws Exception {
        assertEquals(200, writing(frank, "0001").getStatus());
        assertEquals(200, writing(eileen, "0001").getStatus());
        assertNotFound(writing(helen, "0001"));
        assertNotFound(writing(miles, "0001"));
        assertNotFound(writing(null, "0001"));
        assertNotFound(writing(frank, "0002"));
    }

    /** 3.2 */
    public void testWhoeverHasReturnedTheirReviewIsSentOnToIt()
            throws Exception {
        String number = signed();
        assertSendsTo(WORK + "/reviews/" + number, writing(frank, "0001"));
        assertEquals(200, writing(eileen, "0001").getStatus());
    }

    /** 3.3 */
    public void testThePageOfTheWorkGivesTheReviewerTheWay()
            throws Exception {
        String write = "<a href=\"" + WORK + "/review\">";
        assertShows(work(frank), write);
        assertHides(work(helen), write);
        assertHides(work(miles), write);
        String number = signed();
        String read = "<a href=\"" + WORK + "/reviews/" + number + "\">";
        assertHides(work(frank), write);
        assertShows(work(frank), read);
        assertShows(work(eileen), write);
        assertHides(work(eileen), read);
        assertHides(work(helen), read);
        assertHides(work(miles), "/reviews/");
    }

    /** 4.1, 4.2, 4.3 */
    public void testTheFormSaysWhoWillReadWhat() throws Exception {
        Response page = writing(frank, "0001");
        assertShows(page, "<h1>Your review of The Speculative Public</h1>");
        assertShows(page, "<form method=\"post\" action=\"" + WORK
                          + "/review\">");
        assertShows(page, "value=\"accept\"");
        assertShows(page, "value=\"revise\"");
        assertShows(page, "value=\"reject\"");
        assertShows(page, "<label for=\"report\">");
        assertShows(page, "<label for=\"note\">");
        assertShows(page, "without your name");
        assertShows(page, "the editors alone");
        assertShows(page, "cannot be changed");
        assertShows(page, "empty line");
        assert("no token", hidden(page, "token") != null);
        // 4.5: nothing to sign until it has been shown.
        assertShows(page, "name=\"show\"");
        assertHides(page, "name=\"sign\"");
        assertHides(page, "name=\"shown\"");
        assertHides(page, " checked");
    }

    /** 4.4 */
    public void testShowingTheReviewStoresNothing() throws Exception {
        Response page = sent(franks(), "show", "revise", REPORT,
                             "I know the author.", null);
        assertEquals(200, page.getStatus());
        assertShows(page, "<h2>Your review as it will read</h2>");
        assertShows(page, "<p>This is a <strong>careful</strong> paper.</p>");
        assertShows(page, "<p>Its second table does not add up.</p>");
        assertShows(page, "<p>I know the author.</p>");
        // The form keeps what was typed.
        assertShows(page, "This is a *careful* paper.");
        assertShows(page, "value=\"revise\" checked");
        assertHides(page, "value=\"accept\" checked");
        assertShows(page, "name=\"sign\"");
        assert("no mark of what was shown", hidden(page, "shown") != null);
        assertEquals(0, rows("op_review"));
        assertEquals(0, rows("op_assertion"));
    }

    /** 4.4: what is typed is text, whatever it looks like. */
    public void testMarkupTypedIntoAReportIsShownAsItWasTyped()
            throws Exception {
        Response page = sent(franks(), "show", "accept",
                "See <script>alert(1)</script> & weep.", "<b>Bold</b>", null);
        assertShows(page, "<p>See &lt;script&gt;alert(1)&lt;/script&gt;"
                          + " &amp; weep.</p>");
        assertShows(page, "<p>&lt;b&gt;Bold&lt;/b&gt;</p>");
        assertHides(page, "<script>");
        assertHides(page, "<b>");
    }

    /** 4.5, 5.6 */
    public void testWhatWasShownCanBeSigned() throws Exception {
        Request browser = franks();
        Response page = sent(browser, "show", "revise", REPORT,
                             "I know the author.", null);
        Response signed = sent(browser, "sign", "revise", REPORT,
                               "I know the author.", hidden(page, "shown"));
        Review review = reviews.returnedBy(frank, his);
        assert("not signed:\n" + signed.getText(), review != null);
        assertSendsTo(WORK + "/reviews/" + review.getAssertionNo(), signed);
        assertEquals("revise", review.getRecommendation());
        assertEquals("I know the author.", review.getNote());
        assertEquals(1, rows("op_review"));
    }

    /** 4.5 */
    public void testWhatWasChangedSinceIsShownAgainAndNotSigned()
            throws Exception {
        Request browser = franks();
        Response page = sent(browser, "show", "revise", REPORT, "", null);
        Response again = sent(browser, "sign", "reject",
                REPORT + "\r\n\r\nOn reflection, no.", "",
                hidden(page, "shown"));
        assertEquals(200, again.getStatus());
        assertEquals(0, rows("op_review"));
        assertShows(again, "changed");
        assertShows(again, "<p>On reflection, no.</p>");
        assertShows(again, "value=\"reject\" checked");
        // And as it now reads it can be signed.
        assert(!hidden(page, "shown").equals(hidden(again, "shown")));
        assertEquals(302, sent(browser, "sign", "reject",
                REPORT + "\r\n\r\nOn reflection, no.", "",
                hidden(again, "shown")).getStatus());
        assertEquals(1, rows("op_review"));
    }

    /** 4.5 */
    public void testNothingIsSignedThatWasNeverShown() throws Exception {
        Response page = sent(franks(), "sign", "accept", REPORT, "", null);
        assertEquals(200, page.getStatus());
        assertEquals(0, rows("op_review"));
        assertShows(page, "<h2>Your review as it will read</h2>");
        assertShows(page, "name=\"sign\"");
    }

    /** 4.5: line ends do not make it another review (5.2). */
    public void testWhatABrowserDoesToLineEndsIsNoChange() throws Exception {
        Request browser = franks();
        Response page = sent(browser, "show", "accept",
                             "One.\n\nTwo.", "A note.", null);
        assertEquals(302, sent(browser, "sign", "accept",
                "One.\r\n\r\nTwo.\r\n", "A note.\r\n",
                hidden(page, "shown")).getStatus());
    }

    /** 4.6 */
    public void testWhatIsWrongIsSaidBesideItsField() throws Exception {
        Response page = sent(franks(), "show", null, " ", "", null);
        assertEquals(200, page.getStatus());
        assertShows(page, "Please say which of the three you recommend.");
        assertShows(page, "Please write your report here.");
        assertHides(page, "<h2>Your review as it will read</h2>");
        assertHides(page, "name=\"sign\"");
        Response signing = sent(franks(), "sign", "perhaps", REPORT, "",
                                "0123");
        assertShows(signing, "Please say which of the three you recommend.");
        assertShows(signing, "This is a *careful* paper.");
        assertHides(signing, "name=\"sign\"");
        assertEquals(0, rows("op_review"));
    }

    /** 4.1; WEB-2, 6 */
    public void testAFormWithoutItsTokenIsNotSigned() throws Exception {
        Request browser = franks();
        Response page = sent(browser, "show", "accept", REPORT, "", null);
        Map sent = fields(new String[] {
                "sign", "pressed", "recommendation", "accept",
                "report", REPORT, "note", "",
                "shown", hidden(page, "shown") });
        Response refused = writeReview.answer(browser.with(sent));
        assertEquals(200, refused.getStatus());
        assertShows(refused, "sent already");
        assertEquals(0, rows("op_review"));
    }

    /** 3.2, 5.3 */
    public void testNobodyElseSignsThroughThePage() throws Exception {
        Request browser = browser(helen, "POST", WORK + "/review", "0001");
        assertNotFound(writeReview.answer(browser.with(fields(new String[] {
                "sign", "pressed", "recommendation", "accept",
                "report", REPORT }))));
        assertEquals(0, rows("op_review"));
    }

    /** 6.1, 6.2 */
    public void testAReviewIsShownToItsSignerAndTheEditorsOfTheWork()
            throws Exception {
        String number = signed();
        assertEquals(200, review(frank, number).getStatus());
        assertEquals(200, review(helen, number).getStatus());
        assertNotFound(review(miles, number));
        assertNotFound(review(eileen, number));
        assertNotFound(review(helen, "999"));
        assertNotFound(review(helen, "abc"));
    }

    /** 6.2: the letter of 5.5 leads here. */
    public void testWhoeverIsNotSignedInIsSentToSignInAndBack()
            throws Exception {
        String number = signed();
        Request browser = browser(null, "GET", WORK + "/reviews/" + number,
                                  "0001").with(fields(new String[] {
                                          "review", number }));
        assertSendsTo("/sign-in", showReview.answer(browser));
        assertEquals(WORK + "/reviews/" + number,
                     browser.getSession().get("then"));
        // And the same where there is no review, so that the answer
        // says nothing of whether there is one.
        assertSendsTo("/sign-in", review(null, "999"));
    }

    /** 6.3 */
    public void testThePageOfAReviewGivesAllOfIt() throws Exception {
        Response page = review(helen, signed());
        assertShows(page, "<h1>A review of The Speculative Public</h1>");
        assertShows(page, "<a href=\"" + WORK + "\">1999.1/0001</a>");
        assertShows(page, "revision 1");
        assertShows(page, "Frank Stenton");
        assertShows(page, "ask the author to revise it");
        assertShows(page, "<p>This is a <strong>careful</strong> paper.</p>");
        assertShows(page, "<p>I know the author.</p>");
        assertShows(page, "without the reviewer's name");
        assertShows(page, "the editors alone");
    }

    /** 6.3 */
    public void testAReviewWithoutANoteHasNoHeadingForOne()
            throws Exception {
        String number = String.valueOf(reviews.sign(frank, his, "accept",
                REPORT, null).getAssertionNo());
        assertHides(review(helen, number), "<h2>The note");
    }

    /** 6.4 */
    public void testTheListOfReviewersLinksEachReviewReturned()
            throws Exception {
        Request editor = browser(helen, "GET", WORK + "/reviewers", "0001");
        Response before = askReviewers.answer(editor);
        assertHides(before, "/reviews/");
        assertShows(before, "no review returned yet");
        String number = signed();
        Response after = askReviewers.answer(editor);
        assertShows(after, "<a href=\"" + WORK + "/reviews/" + number
                           + "\">review returned</a>");
        assertShows(after, "recommending: revise");
        assertShows(after, "no review returned yet");
    }
}
