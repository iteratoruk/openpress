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
import org.openpress.journal.Decisions;
import org.openpress.journal.Reviews;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The pages on which an editor decides on a paper and on which the
 * decision is read.  The section numbers are those of the note
 * doc/decision.txt (DECISION-1).
 */
public class DecisionPagesTest extends TestCase {

    private static final String WORK = "/works/1999.1/0001";

    private static final String REPORT =
        "This is a *careful* paper.\r\n\r\nIts second table does not"
        + " add up.";

    private static final String WORDS =
        "Dear Mr McCarthy,\r\n\r\nWe should like to publish _this_, once"
        + " its second table adds up.";

    private Scratch scratch;
    private Reviews reviews;
    private Works works;
    private Decisions decisions;
    private DecideWork decideWork;
    private ShowDecision showDecision;
    private AskReviewers askReviewers;
    private ShowWork showWork;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;

    public DecisionPagesTest(String name) {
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
            decisions = new Decisions(scratch.database());
            decideWork = new DecideWork(works, submissions, reviews,
                    decisions, new org.openpress.journal.Revisions(scratch.database(), works), accounts, templates);
            showDecision = new ShowDecision(works, decisions,
                    new org.openpress.journal.Revisions(scratch.database(), works), accounts, templates);
            askReviewers = new AskReviewers(works, reviews,
                    decisions, accounts, templates);
            showWork = new ShowWork(works, submissions, reviews,
                    decisions, new org.openpress.journal.Revisions(scratch.database(), works),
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

    /** The page for deciding, asked for. */
    private Response deciding(Account by, String number) throws Exception {
        return decideWork.answer(browser(by, "GET", WORK + "/decision",
                                         number));
    }

    /** Helen Cam's browser, about to send the form. */
    private Request helens() {
        return browser(helen, "POST", WORK + "/decision", "0001");
    }

    /**
     * The form sent with one of its two buttons and the token of the
     * page it was on.
     *
     * @param shown the hidden field "shown"; null for none
     */
    private Response sent(Request browser, String button, String decision,
                          String words, String shown) throws Exception {
        Map sent = fields(new String[] {
                "token", hidden(decideWork.answer(browser), "token"),
                button, "pressed" });
        if (decision != null) {
            sent.put("decision", decision);
        }
        sent.put("words", words);
        if (shown != null) {
            sent.put("shown", shown);
        }
        return decideWork.answer(browser.with(sent));
    }

    private Response decision(Account by, String number) throws Exception {
        Request browser = browser(by, "GET", WORK + "/decisions/" + number,
                                  "0001");
        return showDecision.answer(browser.with(fields(new String[] {
                "decision", number })));
    }

    private Response work(Account by) {
        return showWork.answer(browser(by, "GET", WORK, "0001"));
    }

    /** Frank Stenton's review, signed; its number. */
    private String reviewed() {
        return String.valueOf(reviews.sign(frank, his, "reject", REPORT,
                "I know the author.").getAssertionNo());
    }

    /** Helen Cam's decision, to ask for revision; its number. */
    private String decided() {
        return String.valueOf(decisions.decide(helen, his, "revise",
                                               WORDS).getAssertionNo());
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
    public void testThePageIsForTheEditorsOfTheWork() throws Exception {
        assertEquals(200, deciding(helen, "0001").getStatus());
        assertNotFound(deciding(miles, "0001"));
        assertNotFound(deciding(frank, "0001"));
        assertNotFound(deciding(null, "0001"));
        assertNotFound(deciding(helen, "0002"));
    }

    /** 3.2 */
    public void testOnceDecidedAnEditorIsSentOnToTheDecision()
            throws Exception {
        String number = decided();
        assertSendsTo(WORK + "/decisions/" + number,
                      deciding(helen, "0001"));
        assertNotFound(deciding(miles, "0001"));
    }

    /** 3.2, 7.4 */
    public void testThePageOfTheWorkLeadsToDecidingAndToTheDecisions()
            throws Exception {
        String decide = "<a href=\"" + WORK + "/decision\">";
        assertShows(work(helen), decide);
        assertHides(work(miles), decide);
        assertHides(work(frank), decide);
        assertHides(work(helen), "/decisions/");
        String number = decided();
        String read = "<a href=\"" + WORK + "/decisions/" + number + "\">";
        assertHides(work(helen), decide);
        assertShows(work(helen), read);
        assertShows(work(miles), read);
        assertHides(work(frank), "/decisions/");
        assertHides(work(eileen), "/decisions/");
    }

    /** 3.4, 4.1, 4.3 */
    public void testTheFormShowsHowTheReviewsStandAndSaysWhatFollows()
            throws Exception {
        String review = reviewed();
        Response page = deciding(helen, "0001");
        assertShows(page, "<h1>Decide on The Speculative Public</h1>");
        assertShows(page, "<a href=\"" + WORK + "/reviews/" + review
                          + "\">review returned</a>");
        assertShows(page, "recommending: reject");
        assertShows(page, "no review returned yet");
        assertShows(page, "<form method=\"post\" action=\"" + WORK
                          + "/decision\">");
        assertShows(page, "value=\"accept\"");
        assertShows(page, "value=\"revise\"");
        assertShows(page, "value=\"reject\"");
        assertShows(page, "<label for=\"words\">");
        assertShows(page, "without the reviewers' names");
        assertShows(page, "cannot be changed");
        assert("no token", hidden(page, "token") != null);
        assertShows(page, "name=\"show\"");
        assertHides(page, "name=\"sign\"");
        assertHides(page, " checked");
    }

    /** 4.4 */
    public void testShowingTheDecisionStoresNothing() throws Exception {
        reviewed();
        Response page = sent(helens(), "show", "revise", WORDS, null);
        assertEquals(200, page.getStatus());
        assertShows(page, "<h2>Your decision as the author will read it</h2>");
        assertShows(page, "ask the author to revise it");
        assertShows(page, "<p>We should like to publish <em>this</em>, once"
                          + " its second table adds up.</p>");
        // What will follow: one report, one reviewer told, one person
        // told that no review is needed.
        assertShows(page, "shown 1 report");
        assertShows(page, "1 reviewer will be told");
        assertShows(page, "1 person will be told");
        assertShows(page, "value=\"revise\" checked");
        assertShows(page, "name=\"sign\"");
        assert("no mark of what was shown", hidden(page, "shown") != null);
        assertEquals(0, rows("op_decision"));
        assertEquals("submitted", works.find("1999.1/0001").getState());
    }

    /** 4.5, 5.7 */
    public void testWhatWasShownCanBeSigned() throws Exception {
        Request browser = helens();
        Response page = sent(browser, "show", "revise", WORDS, null);
        Response signed = sent(browser, "sign", "revise", WORDS,
                               hidden(page, "shown"));
        List made = decisions.ofWork(his.getWorkNo());
        assert("not signed:\n" + signed.getText(), made.size() == 1);
        assertSendsTo(WORK + "/decisions/"
                + ((org.openpress.journal.Decision) made.get(0))
                        .getAssertionNo(), signed);
        assertEquals("awaiting revision",
                     works.find("1999.1/0001").getState());
    }

    /** 4.5 */
    public void testWhatWasChangedSinceIsShownAgainAndNotSigned()
            throws Exception {
        Request browser = helens();
        Response page = sent(browser, "show", "revise", WORDS, null);
        Response again = sent(browser, "sign", "reject", WORDS,
                              hidden(page, "shown"));
        assertEquals(200, again.getStatus());
        assertEquals(0, rows("op_decision"));
        assertShows(again, "changed");
        assertShows(again, "value=\"reject\" checked");
        assertEquals(302, sent(browser, "sign", "reject", WORDS,
                               hidden(again, "shown")).getStatus());
        assertEquals("rejected", works.find("1999.1/0001").getState());
    }

    /** 4.5 */
    public void testNothingIsSignedThatWasNeverShown() throws Exception {
        Response page = sent(helens(), "sign", "accept", WORDS, null);
        assertEquals(200, page.getStatus());
        assertEquals(0, rows("op_decision"));
        assertShows(page, "<h2>Your decision as the author will read it</h2>");
    }

    /** 4.6 */
    public void testWhatIsWrongIsSaidBesideItsField() throws Exception {
        Response page = sent(helens(), "show", null, " ", null);
        assertEquals(200, page.getStatus());
        assertShows(page, "Please say which of the three you have decided.");
        assertShows(page, "Please write to the author here.");
        assertHides(page, "<h2>Your decision as the author will read it</h2>");
        assertHides(page, "name=\"sign\"");
        assertEquals(0, rows("op_decision"));
    }

    /** 4.1; WEB-2, 6 */
    public void testAFormWithoutItsTokenIsNotSigned() throws Exception {
        Request browser = helens();
        Response page = sent(browser, "show", "accept", WORDS, null);
        Response refused = decideWork.answer(browser.with(fields(
                new String[] { "sign", "pressed", "decision", "accept",
                               "words", WORDS,
                               "shown", hidden(page, "shown") })));
        assertEquals(200, refused.getStatus());
        assertShows(refused, "sent already");
        assertEquals(0, rows("op_decision"));
    }

    /** 3.2, 5.3 */
    public void testNobodyElseDecidesThroughThePage() throws Exception {
        Request browser = browser(miles, "POST", WORK + "/decision", "0001");
        assertNotFound(decideWork.answer(browser.with(fields(new String[] {
                "sign", "pressed", "decision", "accept",
                "words", WORDS }))));
        assertEquals(0, rows("op_decision"));
    }

    /** 7.2 */
    public void testADecisionIsShownToTheAuthorAndTheEditorsOfTheWork()
            throws Exception {
        String number = decided();
        assertEquals(200, decision(miles, number).getStatus());
        assertEquals(200, decision(helen, number).getStatus());
        assertNotFound(decision(frank, number));
        assertNotFound(decision(eileen, number));
        assertNotFound(decision(helen, "999"));
        assertNotFound(decision(helen, "abc"));
    }

    /** 7.2: the letter of 5.6 leads here. */
    public void testWhoeverIsNotSignedInIsSentToSignInAndBack()
            throws Exception {
        String number = decided();
        Request browser = browser(null, "GET", WORK + "/decisions/" + number,
                                  "0001").with(fields(new String[] {
                                          "decision", number }));
        assertSendsTo("/sign-in", showDecision.answer(browser));
        assertEquals(WORK + "/decisions/" + number,
                     browser.getSession().get("then"));
        assertSendsTo("/sign-in", decision(null, "999"));
    }

    /** 7.3 */
    public void testThePageGivesTheWordsAndTheReportsWithoutTheirWriters()
            throws Exception {
        reviewed();
        Response page = decision(miles, decided());
        assertShows(page, "<h1>The editors' decision on The Speculative"
                          + " Public</h1>");
        assertShows(page, "<a href=\"" + WORK + "\">1999.1/0001</a>");
        assertShows(page, "revision 1");
        assertShows(page, "ask the author to revise it");
        assertShows(page, "Helen Cam");
        assertShows(page, "<p>We should like to publish <em>this</em>, once"
                          + " its second table adds up.</p>");
        assertShows(page, "<h3>Report 1</h3>");
        assertShows(page, "<p>This is a <strong>careful</strong> paper.</p>");
        // Not who wrote it, what it recommended, or its note.
        assertHides(page, "Stenton");
        assertHides(page, "reject");
        assertHides(page, "I know the author");
        assertHides(page, "/reviews/");
    }

    /** 7.3 */
    public void testADecisionWithNoReportSaysSo() throws Exception {
        Response page = decision(miles, decided());
        assertHides(page, "<h3>Report");
        assertShows(page, "No report on the paper had been returned");
    }

    /** 6.2, 6.3 */
    public void testNobodyIsAskedFromThePageOfReviewersOnceDecided()
            throws Exception {
        Request editor = browser(helen, "GET", WORK + "/reviewers", "0001");
        assertShows(askReviewers.answer(editor), "<form method=\"post\"");
        decided();
        Response page = askReviewers.answer(editor);
        assertHides(page, "<form method=\"post\"");
        assertShows(page, "nobody can be asked to review it now");
        assertShows(page, "no review is needed now");
        assertHides(page, "no review returned yet");
    }

    /** 6.1; REVIEW-2, 3.3 */
    public void testAReviewerIsNoLongerOfferedThePageForWriting()
            throws Exception {
        String write = "<a href=\"" + WORK + "/review\">";
        assertShows(work(eileen), write);
        decided();
        assertHides(work(eileen), write);
    }
}
