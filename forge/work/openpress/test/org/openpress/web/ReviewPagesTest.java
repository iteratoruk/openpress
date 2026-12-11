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
import org.openpress.journal.ReviewRequest;
import org.openpress.journal.Reviews;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The pages by which an editor asks for reviews and somebody asked
 * answers.  The section numbers are those of the note doc/review.txt
 * (REVIEW-1).
 */
public class ReviewPagesTest extends TestCase {

    private static final String REVIEWERS = "/works/1999.1/0001/reviewers";

    private Scratch scratch;
    private Reviews reviews;
    private AskReviewers askReviewers;
    private AnswerRequest answerRequest;
    private ShowWork showWork;
    private ShowAccount showAccount;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;

    public ReviewPagesTest(String name) {
        super(name);
    }

    /**
     * The Stubbs Review, edited by Miles McCarthy and Helen Cam, and
     * a paper of his, 1999.1/0001; Eileen Power and Frank Stenton
     * have accounts.
     */
    protected void setUp() {
        try {
            scratch = new Scratch();
            Accounts accounts = new Accounts(scratch.database(), 259200);
            Journals journals = new Journals(scratch.database());
            Works works = new Works(scratch.database(),
                                    new FileStore(scratch.root()), "1999.1");
            Submissions submissions = new Submissions(scratch.database(),
                                                      works);
            reviews = new Reviews(scratch.database(), 2592000);
            Templates templates = new Templates(new File(
                    System.getProperty("module.directory"),
                    "web/WEB-INF/templates"),
                    new Binder(PostgresConverters.registry()));
            askReviewers = new AskReviewers(works, reviews,
                    new org.openpress.journal.Decisions(scratch.database()), accounts, templates);
            answerRequest = new AnswerRequest(reviews, works, submissions,
                                              accounts, templates);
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
            showAccount = new ShowAccount(accounts, submissions, journals,
                                          reviews, templates);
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
            manuscript.addAuthor("A. N. Other", null);
            manuscript.addFile("manias.tex", scratch.written("manias.tex",
                    "\\documentclass{article}\n"));
            his = submissions.submit(miles, "stubbs", manuscript);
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

    private static Map fields(String[] pairs) {
        Map fields = new HashMap();
        for (int i = 0; i < pairs.length; i += 2) {
            fields.put(pairs[i], pairs[i + 1]);
        }
        return fields;
    }

    /** A browser signed in to the account, or to none. */
    private static Request browser(Account by, String method, String path) {
        Request browser = new Request("r", method, path, null);
        if (by != null) {
            SignedIn.signIn(browser.beginSession(), by);
        }
        return browser;
    }

    private static String token(Response page) {
        String mark = "name=\"token\" value=\"";
        int at = page.getText().indexOf(mark);
        if (at < 0) {
            throw new IllegalStateException("no token in:\n"
                                            + page.getText());
        }
        return page.getText().substring(at + mark.length(),
                                        at + mark.length() + 32);
    }

    /** The page of the reviewers of his paper, or of another number. */
    private Response reviewers(Account by, String number) throws Exception {
        return askReviewers.answer(browser(by, "GET", "/works/1999.1/"
                + number + "/reviewers").with(fields(new String[] {
                        "prefix", "1999.1", "number", number })));
    }

    /** The form of that page sent, with its token, by a signed-in editor. */
    private Response sent(Account by, String name,
                          String address) throws Exception {
        Request browser = browser(by, "POST", REVIEWERS).with(fields(
                new String[] { "prefix", "1999.1", "number", "0001" }));
        return askReviewers.answer(browser.with(fields(new String[] {
                "token", token(askReviewers.answer(browser)),
                "name", name, "address", address })));
    }

    /** Helen asks somebody; the token of the letter. */
    private String asked(String name, String address) throws Exception {
        reviews.ask(helen, his, name, address);
        return (String) ObjectLiteral.read(scratch.found(
                "select body from job where sequence ="
                + " (select max(sequence) from job)")).get("token");
    }

    private Response link(Account by, String method, String token,
                          String answer) throws Exception {
        Request browser = browser(by, method, "/review/" + token).with(
                fields(new String[] { "request", token }));
        if ("POST".equals(method)) {
            Response form = answerRequest.answer(browser);
            if (form.getStatus() != 200) {
                return form;
            }
            Map sent = fields(new String[] { "token", token(form) });
            if (answer != null) {
                sent.put("answer", answer);
            }
            browser = browser.with(sent);
        }
        return answerRequest.answer(browser);
    }

    private Response work(Account by) {
        return showWork.answer(browser(by, "GET", "/works/1999.1/0001").with(
                fields(new String[] { "prefix", "1999.1",
                                      "number", "0001" })));
    }

    private String standing() {
        List requests = reviews.ofWork(his.getWorkNo());
        assertEquals(1, requests.size());
        return ((ReviewRequest) requests.get(0)).getStanding();
    }

    private int letters() throws Exception {
        return Integer.parseInt(scratch.found("select count(*) from job"
                                              + " where queue = 'mail'"));
    }

    private void assertShows(Response response, String text) {
        assert("no \"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) >= 0);
    }

    private void assertNotFound(Response response) {
        assertEquals(404, response.getStatus());
        assertEquals(Response.notFound().getText(), response.getText());
    }

    private void assertSendsTo(String address, Response response) {
        assertEquals(302, response.getStatus());
        assertEquals(address, response.getHeaders().get("Location"));
    }

    private void assertCannotBeUsed(Response response) {
        assertEquals(404, response.getStatus());
        assertShows(response, "<h1>This link cannot be used</h1>");
    }

    /** 3.1, 3.2 */
    public void testTheReviewersOfAWorkAreForItsEditorsOnly()
            throws Exception {
        assertEquals(200, reviewers(helen, "0001").getStatus());
        assertNotFound(reviewers(miles, "0001"));
        assertNotFound(reviewers(eileen, "0001"));
        assertNotFound(reviewers(frank, "0001"));
        assertNotFound(reviewers(null, "0001"));
        assertNotFound(reviewers(helen, "0099"));
        // Nor by sending the form.
        assertNotFound(askReviewers.answer(browser(miles, "POST", REVIEWERS)
                .with(fields(new String[] {
                        "prefix", "1999.1", "number", "0001",
                        "name", "Frank Stenton",
                        "address", "F.Stenton@example.org" }))));
        assertEquals(0, reviews.ofWork(his.getWorkNo()).size());
    }

    /** 3.2 */
    public void testThePageOfTheWorkLeadsItsEditorsToItsReviewers()
            throws Exception {
        String link = "<a href=\"" + REVIEWERS + "\">";
        assertShows(work(helen), link);
        assert("the submitter is led there",
               work(miles).getText().indexOf("reviewers") < 0);
        reviews.answer(asked("Frank Stenton", "F.Stenton@example.org"),
                       frank, true);
        assertEquals(200, work(frank).getStatus());
        assert("a reviewer is led there",
               work(frank).getText().indexOf("reviewers") < 0);
    }

    /** 3.3 */
    public void testNobodyAskedYetIsSaid() throws Exception {
        Response page = reviewers(helen, "0001");
        assertShows(page, "<h1>Reviewers of The Speculative Public</h1>");
        assertShows(page, "Nobody has been asked to review this paper yet.");
        assertShows(page, "<a href=\"/works/1999.1/0001\">");
    }

    /** 3.3 */
    public void testThePageListsWhoWasAskedAndHowEachStands()
            throws Exception {
        asked("Frank Stenton", "F.Stenton@example.org");
        reviews.answer(asked("F. W. Maitland", "Maitland@example.org"),
                       frank, true);
        reviews.answer(asked("Eileen Power", "Eileen.Power@example.ac.uk"),
                       eileen, false);
        new Reviews(scratch.database(), 0).ask(helen, his, "T. F. Tout",
                                               "Tout@example.org");
        String text = reviewers(helen, "0001").getText();
        String[] lines = {
            "Frank Stenton, F.Stenton@example.org, asked by Helen Cam on ",
            "no answer yet",
            "F. W. Maitland, Maitland@example.org, asked by Helen Cam on ",
            "agreed on ", "signed in as Frank Stenton",
            "Eileen Power, Eileen.Power@example.ac.uk, asked by Helen Cam",
            "declined on ",
            "T. F. Tout, Tout@example.org, asked by Helen Cam on ",
            "did not answer in time"
        };
        int at = 0;
        for (int i = 0; i < lines.length; i++) {
            int found = text.indexOf(lines[i], at);
            assert("no \"" + lines[i] + "\" after " + at + " in:\n" + text,
                   found >= 0);
            at = found;
        }
        assert(text, text.indexOf("Nobody has been asked") < 0);
    }

    /** 3.4, 3.6 */
    public void testAnEditorAsksSomebody() throws Exception {
        Response response = sent(helen, "Frank Stenton",
                                 "F.Stenton@example.org");
        assertSendsTo(REVIEWERS, response);
        assertEquals("asked", standing());
        assertEquals(1, letters());
        assertShows(reviewers(helen, "0001"), "Frank Stenton,");
    }

    /** 3.4, 3.5; WEB-2, 5 */
    public void testWhatIsWrongIsSaidBesideItsField() throws Exception {
        Response page = sent(helen, "", "Frank Stenton at Reading");
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong class=\"refusal\">Please give the name");
        assertShows(page, "<strong class=\"refusal\">That is not a mail"
                          + " address");
        assertShows(page, "value=\"Frank Stenton at Reading\"");
        page = sent(helen, "Miles McCarthy", "miles.mccarthy@example.ac.uk");
        assertShows(page, "<strong class=\"refusal\">That is the address of"
                          + " the person who submitted");
        assertEquals(0, reviews.ofWork(his.getWorkNo()).size());
        assertEquals(0, letters());
    }

    /** 3.4; WEB-2, 6 */
    public void testAFormWithoutItsTokenAsksNobody() throws Exception {
        Response page = askReviewers.answer(browser(helen, "POST", REVIEWERS)
                .with(fields(new String[] {
                        "prefix", "1999.1", "number", "0001",
                        "name", "Frank Stenton",
                        "address", "F.Stenton@example.org" })));
        assertEquals(200, page.getStatus());
        assertEquals(0, reviews.ofWork(his.getWorkNo()).size());
    }

    /** 5.1 */
    public void testALinkThatCannotBeUsedSaysSo() throws Exception {
        String none = "0123456789abcdef0123456789abcdef";
        assertCannotBeUsed(link(frank, "GET", none, null));
        // Before any signing in: nobody is sent to sign in for nothing.
        assertCannotBeUsed(link(null, "GET", none, null));
        String token = asked("Frank Stenton", "F.Stenton@example.org");
        reviews.answer(token, frank, true);
        assertCannotBeUsed(link(frank, "GET", token, null));
    }

    /** 5.2; SUBMIT-1, 4.1 */
    public void testAStrangerIsSentToSignInAndBack() throws Exception {
        String token = asked("Frank Stenton", "F.Stenton@example.org");
        Request stranger = browser(null, "GET", "/review/" + token).with(
                fields(new String[] { "request", token }));
        assertSendsTo("/sign-in", answerRequest.answer(stranger));
        assertEquals("/review/" + token, stranger.getSession().get("then"));
        assertEquals("asked", standing());
    }

    /** 5.3 */
    public void testTheSubmitterCannotUseTheLink() throws Exception {
        String token = asked("M. McCarthy", "Miles@example.org");
        assertCannotBeUsed(link(miles, "GET", token, null));
        assertCannotBeUsed(link(miles, "POST", token, "yes"));
        assertEquals("asked", standing());
    }

    /** 5.4 */
    public void testThePageSaysWhatIsAskedAndOffersTheTwoAnswers()
            throws Exception {
        String token = asked("Frank Stenton", "F.Stenton@example.org");
        Response page = link(frank, "GET", token, null);
        assertEquals(200, page.getStatus());
        assertShows(page, "Helen Cam");
        assertShows(page, "The Stubbs Review");
        assertShows(page, "The Speculative Public");
        assertShows(page, "<li>Miles McCarthy, Wolfson College</li>");
        assertShows(page, "<li>A. N. Other</li>");
        assertShows(page, "Who bought railway shares in 1845.");
        assertShows(page, "<form method=\"post\" action=\"/review/" + token
                          + "\">");
        assertShows(page, "name=\"answer\" id=\"yes\" value=\"yes\">");
        assertShows(page, "name=\"answer\" id=\"no\" value=\"no\">");
        assertEquals("asked", standing());
    }

    /** 5.4 */
    public void testOneOfTheTwoAnswersMustBeChosen() throws Exception {
        String token = asked("Frank Stenton", "F.Stenton@example.org");
        Response page = link(frank, "POST", token, null);
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong class=\"refusal\">Please choose");
        assertEquals(200, link(frank, "POST", token, "perhaps").getStatus());
        assertEquals("asked", standing());
    }

    /** 5.5, 5.7, 6.1 */
    public void testWhoeverAgreesIsSentOnToThePaper() throws Exception {
        String token = asked("Frank Stenton", "F.Stenton@example.org");
        assertNotFound(work(frank));
        assertSendsTo("/works/1999.1/0001", link(frank, "POST", token, "yes"));
        assertEquals("agreed", standing());
        assertEquals(200, work(frank).getStatus());
    }

    /** 5.5, 5.7 */
    public void testWhoeverDeclinesIsThanked() throws Exception {
        String token = asked("Frank Stenton", "F.Stenton@example.org");
        assertSendsTo("/review/declined", link(frank, "POST", token, "no"));
        assertEquals("declined", standing());
        assertNotFound(work(frank));
    }

    /** 6.2 */
    public void testTheAccountPageListsThePapersOneReviews()
            throws Exception {
        reviews.answer(asked("Frank Stenton", "F.Stenton@example.org"),
                       frank, true);
        Response his = showAccount.answer(browser(frank, "GET", "/account"));
        assertShows(his, "<h2>Papers you are reviewing</h2>");
        assertShows(his, "<a href=\"/works/1999.1/0001\">The Speculative"
                         + " Public</a>, for The Stubbs Review");
        Response hers = showAccount.answer(browser(eileen, "GET",
                                                   "/account"));
        assert(hers.getText(),
               hers.getText().indexOf("Papers you are reviewing") < 0);
    }
}
