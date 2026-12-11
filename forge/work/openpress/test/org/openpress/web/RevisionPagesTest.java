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
import com.iterator.web.Upload;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Decisions;
import org.openpress.journal.Reviews;
import org.openpress.journal.Revisions;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The pages on which an author sends a revised paper and on which
 * the reply sent with it is read.  The section numbers are those of
 * the note doc/revision.txt (REVISE-1).
 */
public class RevisionPagesTest extends TestCase {

    private static final String WORK = "/works/1999.1/0001";

    private static final String REPORT =
        "This is a *careful* paper.\r\n\r\nIts second table does not"
        + " add up.";

    private static final String REPLY =
        "Dear Dr Cam,\r\n\r\nThe second table now adds up.\r\n\r\nI have"
        + " _not_ cut the third section.";

    private static final String WORDS =
        "Dear Mr McCarthy,\r\n\r\nWe should like to publish _this_, once"
        + " its second table adds up.";

    private Scratch scratch;
    private Reviews reviews;
    private Works works;
    private Decisions decisions;
    private DecideWork decideWork;
    private ShowDecision showDecision;
    private Revisions revisions;
    private Typesettings typesettings;
    private ReviseWork reviseWork;
    private ShowReply showReply;
    private AskReviewers askReviewers;
    private ShowWork showWork;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;

    public RevisionPagesTest(String name) {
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
            revisions = new Revisions(scratch.database(), works);
            typesettings = new Typesettings(scratch.database(), works);
            decideWork = new DecideWork(works, submissions, reviews,
                    decisions, revisions, accounts, templates);
            showDecision = new ShowDecision(works, decisions, revisions,
                                            accounts, templates);
            reviseWork = new ReviseWork(works, submissions, decisions,
                                        revisions, accounts, templates);
            showReply = new ShowReply(works, revisions, accounts, templates);
            askReviewers = new AskReviewers(works, reviews,
                    decisions, accounts, templates);
            showWork = new ShowWork(works, submissions, reviews,
                    decisions, revisions, new org.openpress.journal.Rounds(scratch.database()),
                    new org.openpress.journal.Publications(scratch.database()),
                    new org.openpress.journal.Corrections(scratch.database()),
                    new org.openpress.journal.Withdrawals(scratch.database()),
                    new org.openpress.journal.Retractions(scratch.database()),
                    new org.openpress.journal.Withholdings(scratch.database()),
                    new org.openpress.citation.Citations(scratch.database()),
                    new org.openpress.identity.Identities(scratch.database(),
                            "1999.2"),
                    accounts, typesettings, templates);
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

    /** The page for revising, asked for. */
    private Response revising(Account by, String number) throws Exception {
        return reviseWork.answer(browser(by, "GET", WORK + "/revision",
                                         number));
    }

    /** Miles McCarthy's browser, about to send the form. */
    private Request miless() {
        return browser(miles, "POST", WORK + "/revision", "0001");
    }

    /** The files of the paper as revised. */
    private Map files() {
        Map uploads = new HashMap();
        File paper = scratch.written("revised.tex",
                "\\documentclass{article}\n% revised\n");
        uploads.put("paper", new Upload("paper", "manias.tex", null,
                                        paper.length(), paper));
        return uploads;
    }

    /**
     * The form sent with one of its buttons and the token of the page
     * it was on.
     *
     * @param title null for none
     * @param reply null for no such field
     * @param shown the hidden field "shown"; null for none
     * @param uploads null for no files
     */
    private Response sent(Request browser, String button, String title,
                          String reply, String shown, Map uploads)
            throws Exception {
        Map sent = fields(new String[] {
                "token", hidden(reviseWork.answer(browser), "token"),
                button, "pressed",
                "abstract", "Who bought railway shares, and who did not.",
                "byline", "Miles McCarthy\nA. N. Other\n" });
        if (title != null) {
            sent.put("title", title);
        }
        if (reply != null) {
            sent.put("reply", reply);
        }
        if (shown != null) {
            sent.put("shown", shown);
        }
        return reviseWork.answer(uploads == null ? browser.with(sent)
                                 : browser.with(sent, uploads));
    }

    private static final String TITLE = "The Speculative Public, Revised";

    private Response decision(Account by, String number) throws Exception {
        Request browser = browser(by, "GET", WORK + "/decisions/" + number,
                                  "0001");
        return showDecision.answer(browser.with(fields(new String[] {
                "decision", number })));
    }

    private Response reply(Account by, String number) throws Exception {
        Request browser = browser(by, "GET", WORK + "/replies/" + number,
                                  "0001");
        return showReply.answer(browser.with(fields(new String[] {
                "reply", number })));
    }

    private Response work(Account by) {
        return showWork.answer(browser(by, "GET", WORK, "0001"));
    }

    /** Helen Cam's decision, to ask for revision; its number. */
    private String decided() {
        return String.valueOf(decisions.decide(helen, his, "revise",
                                               WORDS).getAssertionNo());
    }

    /** Miles's revised paper and reply, taken; the reply's number. */
    private String revised() throws Exception {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle(TITLE);
        manuscript.addAuthor("Miles McCarthy", null);
        manuscript.addFile("manias.tex", scratch.written("manias.tex",
                "\\documentclass{article}\n"));
        if (revisions.revise(miles, his, manuscript, REPLY) == null) {
            throw new IllegalStateException("not taken");
        }
        return scratch.found("select max(assertion_no) from op_reply");
    }

    /** The latest revision of his paper could not be typeset. */
    private void failed() {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(his.getWorkNo());
        typesetting.setRevisionNo(now().getRevisions().size());
        typesetting.setOutcome(Typesetting.FAILED);
        typesetting.setReason("TeX stopped at an error.");
        typesettings.record(typesetting);
    }

    /** His paper as it now is. */
    private Work now() {
        return works.find("1999.1/0001");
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

    /** 3, 4.1 */
    public void testThePageIsForTheAuthorWhileARevisedPaperWouldBeTaken()
            throws Exception {
        assertNotFound(revising(miles, "0001"));
        decided();
        assertEquals(200, revising(miles, "0001").getStatus());
        assertNotFound(revising(helen, "0001"));
        assertNotFound(revising(frank, "0001"));
        assertNotFound(revising(null, "0001"));
        assertNotFound(revising(miles, "0002"));
    }

    /** 4.1 */
    public void testThePagesOfTheWorkAndOfTheDecisionLeadThere()
            throws Exception {
        String revise = "<a href=\"" + WORK + "/revision\">";
        assertHides(work(miles), revise);
        String number = decided();
        assertShows(work(miles), revise);
        assertShows(decision(miles, number), revise);
        assertHides(work(helen), revise);
        assertHides(decision(helen, number), revise);
        revised();
        assertHides(work(miles), revise);
        assertHides(decision(miles, number), revise);
    }

    /** 4.2, 4.3, 4.4 */
    public void testTheFormComesFilledInFromTheLatestRevision()
            throws Exception {
        String number = decided();
        Response page = revising(miles, "0001");
        assertShows(page, "<h1>Revise The Speculative Public</h1>");
        assertShows(page, "<form method=\"post\" action=\"" + WORK
                          + "/revision\" enctype=\"multipart/form-data\">");
        assertShows(page, "value=\"The Speculative Public\"");
        assertShows(page, ">Who bought railway shares in 1845.</textarea>");
        assertShows(page, ">Miles McCarthy\n</textarea>");
        assertHides(page, "name=\"journal\"");
        assertShows(page, "name=\"paper\"");
        assertShows(page, "Every file must be sent again");
        assertShows(page, "<a href=\"" + WORK + "/decisions/" + number
                          + "\">");
        assertShows(page, "<label for=\"reply\">");
        assertShows(page, "cannot be changed");
        assert("no token", hidden(page, "token") != null);
        assertShows(page, "name=\"show\"");
        assertHides(page, "name=\"send\"");
    }

    /** 4.5 */
    public void testShowingTheReplyStoresNothingAndKeepsNoFile()
            throws Exception {
        decided();
        Response page = sent(miless(), "show", TITLE, REPLY, null, files());
        assertEquals(200, page.getStatus());
        assertShows(page, "<h2>Your reply as the editors will read it</h2>");
        assertShows(page, "<p>I have <em>not</em> cut the third section.</p>");
        assertShows(page, "value=\"" + TITLE + "\"");
        assertShows(page, "Now choose the files");
        assertShows(page, "name=\"send\"");
        assert("no mark of what was shown", hidden(page, "shown") != null);
        assertEquals(1, now().getRevisions().size());
        assertEquals(0, rows("op_reply"));
        assertEquals("awaiting revision", now().getState());
    }

    /** 4.6, 5.5 */
    public void testARevisedPaperIsTakenWithTheReplyAsItWasShown()
            throws Exception {
        decided();
        Request browser = miless();
        Response page = sent(browser, "show", TITLE, REPLY, null, null);
        Response taken = sent(browser, "send", TITLE, REPLY,
                              hidden(page, "shown"), files());
        assert("not taken:\n" + taken.getText(),
               now().getRevisions().size() == 2);
        assertSendsTo(WORK, taken);
        assertEquals("revised", now().getState());
        assertEquals(1, rows("op_reply"));
        Work work = now();
        org.openpress.work.Revision latest = (org.openpress.work.Revision)
                work.getRevisions().get(1);
        assertEquals(TITLE, latest.getTitle());
        assertEquals("Who bought railway shares, and who did not.",
                     latest.getAbstract());
        assertEquals(2, latest.getByline().size());
        assertEquals(1, latest.getFiles().size());
    }

    /** 4.6 */
    public void testAReplyChangedSinceItWasShownIsShownAgainAndNothingTaken()
            throws Exception {
        decided();
        Request browser = miless();
        Response page = sent(browser, "show", TITLE, REPLY, null, null);
        Response again = sent(browser, "send", TITLE, REPLY + "\n\nAnd more.",
                              hidden(page, "shown"), files());
        assertEquals(200, again.getStatus());
        assertEquals(1, now().getRevisions().size());
        assertShows(again, "changed your reply");
        assertShows(again, "<p>And more.</p>");
        assertShows(again, "name=\"send\"");
        assertEquals(302, sent(browser, "send", TITLE,
                REPLY + "\n\nAnd more.", hidden(again, "shown"),
                files()).getStatus());
        assertEquals(2, now().getRevisions().size());
    }

    /** 4.6 */
    public void testNothingIsTakenWithAReplyThatWasNeverShown()
            throws Exception {
        decided();
        Response page = sent(miless(), "send", TITLE, REPLY, null, files());
        assertEquals(200, page.getStatus());
        assertEquals(1, now().getRevisions().size());
        assertShows(page, "<h2>Your reply as the editors will read it</h2>");
    }

    /** 4.7 */
    public void testWhatIsWrongIsSaidBesideItsField() throws Exception {
        decided();
        Request browser = miless();
        Response page = sent(browser, "show", "", " ", null, null);
        assertEquals(200, page.getStatus());
        assertShows(page, "Please give the title of the paper.");
        assertShows(page, "Please tell the editors here what you have"
                          + " changed.");
        assertHides(page, "<h2>Your reply as the editors will read it</h2>");
        assertHides(page, "name=\"send\"");
        // With the reply shown and in order, but no paper sent.
        page = sent(browser, "show", TITLE, REPLY, null, null);
        Response refused = sent(browser, "send", TITLE, REPLY,
                                hidden(page, "shown"), null);
        assertEquals(200, refused.getStatus());
        assertShows(refused, "Please choose the LaTeX source of the paper.");
        assertShows(refused, "name=\"send\"");
        assertEquals(1, now().getRevisions().size());
        assertEquals(0, rows("op_reply"));
    }

    /** 4.4, 4.6, 5.1 */
    public void testAProofIsMendedWithoutAReply() throws Exception {
        failed();
        Response page = revising(miles, "0001");
        assertEquals(200, page.getStatus());
        assertShows(page, "could not be typeset");
        assertHides(page, "name=\"reply\"");
        assertHides(page, "name=\"show\"");
        assertShows(page, "name=\"send\"");
        assertHides(page, "/decisions/");
        Response taken = sent(miless(), "send", TITLE, null, null, files());
        assertSendsTo(WORK, taken);
        assertEquals(2, now().getRevisions().size());
        assertEquals("submitted", now().getState());
        assertEquals(0, rows("op_reply"));
        // Nothing more is taken until that revision has been typeset.
        assertNotFound(revising(miles, "0001"));
    }

    /** 4.2; WEB-2, 6 */
    public void testAFormWithoutItsTokenTakesNothing() throws Exception {
        decided();
        Request browser = miless();
        Response page = sent(browser, "show", TITLE, REPLY, null, null);
        Response refused = reviseWork.answer(browser.with(fields(
                new String[] { "send", "pressed", "title", TITLE,
                               "byline", "Miles McCarthy\n", "reply", REPLY,
                               "shown", hidden(page, "shown") }), files()));
        assertEquals(200, refused.getStatus());
        assertShows(refused, "sent already");
        assertEquals(1, now().getRevisions().size());
    }

    /** 3.1, 3.4 */
    public void testNobodyElseSendsThroughThePage() throws Exception {
        decided();
        Request browser = browser(helen, "POST", WORK + "/revision", "0001");
        assertNotFound(reviseWork.answer(browser.with(fields(new String[] {
                "send", "pressed", "title", TITLE,
                "byline", "Helen Cam\n", "reply", REPLY }), files())));
        assertEquals(1, now().getRevisions().size());
    }

    /** 7.2 */
    public void testAReplyIsShownToTheEditorsOfTheWorkAndItsAuthor()
            throws Exception {
        reviews.sign(frank, his, "reject", REPORT, null);
        String decision = decided();
        String number = revised();
        assertEquals(200, reply(helen, number).getStatus());
        assertEquals(200, reply(miles, number).getStatus());
        assertNotFound(reply(frank, number));
        assertNotFound(reply(eileen, number));
        assertNotFound(reply(helen, decision));
        assertNotFound(reply(helen, "999"));
        assertNotFound(reply(helen, "abc"));
    }

    /** 7.2: the letter of 5.4 leads here. */
    public void testWhoeverIsNotSignedInIsSentToSignInAndBack()
            throws Exception {
        decided();
        String number = revised();
        Request browser = browser(null, "GET", WORK + "/replies/" + number,
                                  "0001").with(fields(new String[] {
                                          "reply", number }));
        assertSendsTo("/sign-in", showReply.answer(browser));
        assertEquals(WORK + "/replies/" + number,
                     browser.getSession().get("then"));
        assertSendsTo("/sign-in", reply(null, "999"));
    }

    /** 7.3 */
    public void testThePageOfAReplyGivesWhoWhenAndTheWords()
            throws Exception {
        String decision = decided();
        Response page = reply(helen, revised());
        assertShows(page, "<h1>The author's reply on " + TITLE + "</h1>");
        assertShows(page, "<a href=\"" + WORK + "\">1999.1/0001</a>");
        assertShows(page, "Miles McCarthy");
        assertShows(page, "revision 2");
        assertShows(page, "<a href=\"" + WORK + "/decisions/" + decision
                          + "\">");
        assertShows(page, "<p>I have <em>not</em> cut the third section.</p>");
    }

    /** 7.4 */
    public void testThePageOfTheWorkListsItsRepliesForEditorsAndAuthor()
            throws Exception {
        reviews.sign(frank, his, "reject", REPORT, null);
        decided();
        assertHides(work(helen), "/replies/");
        String link = "<a href=\"" + WORK + "/replies/" + revised() + "\">";
        assertShows(work(helen), link);
        assertShows(work(miles), link);
        // Frank Stenton reviewed it and sees the revised paper, but
        // not what its author wrote to the editors.
        assertEquals(200, work(frank).getStatus());
        assertHides(work(frank), "/replies/");
    }

    /** 7.4 */
    public void testThePageOfDecidingLeadsToTheReply() throws Exception {
        Request editor = browser(helen, "GET", WORK + "/decision", "0001");
        assertHides(decideWork.answer(editor), "/replies/");
        decided();
        String link = "<a href=\"" + WORK + "/replies/" + revised() + "\">";
        Response page = decideWork.answer(editor);
        assertEquals(200, page.getStatus());
        assertShows(page, link);
        assertShows(page, "<h1>Decide on " + TITLE + "</h1>");
    }

    /** 8.1, 8.2 */
    public void testAReviewerToldNoReviewWasNeededSeesTheWorkNoLonger()
            throws Exception {
        reviews.sign(frank, his, "reject", REPORT, null);
        assertEquals(200, work(eileen).getStatus());
        decided();
        assertEquals(200, work(frank).getStatus());
        assertNotFound(work(eileen));
    }
}
