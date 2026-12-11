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
import org.openpress.journal.Passings;
import org.openpress.journal.Revisions;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The pages on which an author sends the final copy of an accepted
 * paper and passes its proof for press.  The section numbers are
 * those of the note doc/press.txt (PRESS-1).
 */
public class PressPagesTest extends TestCase {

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
    private Passings passings;
    private PassForPress passForPress;
    private AskReviewers askReviewers;
    private ShowWork showWork;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;

    public PressPagesTest(String name) {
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
            passings = new Passings(scratch.database());
            passForPress = new PassForPress(works, passings, accounts,
                                            templates);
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

    /** A typesetting of the latest revision that made a proof. */
    private void typeset() {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(his.getWorkNo());
        typesetting.setRevisionNo(now().getRevisions().size());
        typesetting.setOutcome(Typesetting.TYPESET);
        typesetting.setProof("manias.pdf");
        typesetting.setPages(new Integer(3));
        typesettings.record(typesetting);
    }

    /** Typeset, and accepted by Helen Cam; the decision's number. */
    private String accepted() {
        typeset();
        return String.valueOf(decisions.decide(helen, his, "accept",
                                               WORDS).getAssertionNo());
    }

    /** The page of passing for press, asked for. */
    private Response pressing(Account by, String number) throws Exception {
        return passForPress.answer(browser(by, "GET", "/works/1999.1/"
                + number + "/press", number));
    }

    /**
     * The form of that page sent by Miles McCarthy with the token of
     * the page it was on.
     *
     * @param agreed null for a box not ticked
     * @param shown null for what the page itself carries
     */
    private Response passed(String agreed, String shown) throws Exception {
        Request browser = browser(miles, "POST", WORK + "/press", "0001");
        Response page = passForPress.answer(browser);
        Map sent = fields(new String[] { "token", hidden(page, "token") });
        if (agreed != null) {
            sent.put("agreed", agreed);
        }
        String carried = shown != null ? shown : hidden(page, "shown");
        if (carried != null) {
            sent.put("shown", carried);
        }
        return passForPress.answer(browser.with(sent));
    }

    /** 5.1 */
    public void testThePageIsForTheSubmitterOfAnAcceptedPaper()
            throws Exception {
        typeset();
        assertNotFound(pressing(miles, "0001"));
        decisions.decide(helen, his, "accept", WORDS);
        assertEquals(200, pressing(miles, "0001").getStatus());
        assertNotFound(pressing(helen, "0001"));
        assertNotFound(pressing(frank, "0001"));
        assertNotFound(pressing(miles, "0002"));
    }

    /** 6.2 */
    public void testAReaderWhoIsNotSignedInIsSentToSignIn() throws Exception {
        accepted();
        assertSendsTo("/sign-in", pressing(null, "0001"));
        assertSendsTo("/sign-in", pressing(null, "0999"));
    }

    /** 5.2 */
    public void testWithoutAProofThereIsNothingToPass() throws Exception {
        decisions.decide(helen, his, "accept", WORDS);
        Response waiting = pressing(miles, "0001");
        assertEquals(200, waiting.getStatus());
        assertShows(waiting, "is waiting to be typeset");
        assertHides(waiting, "name=\"agreed\"");
        failed();
        Response none = pressing(miles, "0001");
        assertShows(none, "could not be typeset");
        assertShows(none, "TeX stopped at an error.");
        assertShows(none, "<a href=\"" + WORK + "/revision\">");
        assertHides(none, "name=\"agreed\"");
        assertEquals(200, passed("yes", "0123").getStatus());
        assertEquals(0, rows("op_passing"));
    }

    /** 5.3 */
    public void testThePageGivesTheProofTheTermsAndABoxToTick()
            throws Exception {
        accepted();
        Response page = pressing(miles, "0001");
        assertShows(page, "<h1>Pass The Speculative Public for press</h1>");
        assertShows(page, "<a href=\"" + WORK + "/typeset/1/manias.pdf\">");
        assertShows(page, "3 pages");
        assertShows(page, "from revision 1");
        assertShows(page, "<h2>The Terms of Publication</h2>");
        assertShows(page, "The copyright in it is theirs");
        assertShows(page, "<input type=\"checkbox\" name=\"agreed\""
                          + " id=\"agreed\" value=\"yes\">");
        assertShows(page, "<label for=\"agreed\">");
        assertShows(page, "It may be published as it stands");
        assertShows(page, "cannot be undone");
        assertEquals(40, hidden(page, "shown").length());
    }

    /** 5.3 */
    public void testNothingIsPassedUntilTheBoxIsTicked() throws Exception {
        accepted();
        Response refused = passed(null, null);
        assertEquals(200, refused.getStatus());
        assertShows(refused, "<strong class=\"refusal\">Nothing is passed"
                             + " for press until this box is ticked.");
        assertEquals(0, rows("op_passing"));
        assertEquals("accepted", now().getState());
    }

    /** 5.5, 5.7 */
    public void testTickedAndSentThePaperIsPassed() throws Exception {
        accepted();
        assertSendsTo(WORK, passed("yes", null));
        assertEquals(1, rows("op_passing"));
        assertEquals("passed for press", now().getState());
    }

    /** 5.4; WEB-2, 6 */
    public void testOnlyTheProofThatWasShownIsPassed() throws Exception {
        accepted();
        String shown = hidden(pressing(miles, "0001"), "shown");
        // The paper is typeset again meanwhile.
        typeset();
        Response again = passed("yes", shown);
        assertEquals(200, again.getStatus());
        assertShows(again, "has changed since this page was shown to you");
        assertShows(again, "<a href=\"" + WORK + "/typeset/2/manias.pdf\">");
        assertEquals(0, rows("op_passing"));
        assert("the same proof", !shown.equals(hidden(again, "shown")));
        // And nothing without the token of the page.
        Request browser = browser(miles, "POST", WORK + "/press", "0001");
        Response tokenless = passForPress.answer(browser.with(fields(
                new String[] { "agreed", "yes",
                               "shown", hidden(again, "shown") })));
        assertEquals(200, tokenless.getStatus());
        assertEquals(0, rows("op_passing"));
        assertSendsTo(WORK, passed("yes", null));
        assertEquals(1, rows("op_passing"));
    }

    /** 6.1, 6.2, 5.6 */
    public void testOncePassedThePageGivesThePassing() throws Exception {
        accepted();
        passed("yes", null);
        Response page = pressing(miles, "0001");
        assertEquals(200, page.getStatus());
        assertShows(page,
                    "<h1>The Speculative Public: passed for press</h1>");
        assertShows(page, "Miles McCarthy passed revision 1");
        assertShows(page, "<a href=\"" + WORK + "/typeset/1/manias.pdf\">");
        assertShows(page, "<h2>The Terms of Publication</h2>");
        assertShows(page, "every author of it has agreed");
        assertHides(page, "name=\"agreed\"");
        assertEquals(200, pressing(helen, "0001").getStatus());
        // Not a reviewer of it, nor a stranger.
        assertNotFound(pressing(eileen, "0001"));
        // Sent again, nothing more is passed.
        assertEquals(200, passed("yes", "0123").getStatus());
        assertEquals(1, rows("op_passing"));
    }

    /** 5.1, 6.3 */
    public void testThePageOfTheWorkLeadsThere() throws Exception {
        String press = "<a href=\"" + WORK + "/press\">";
        String revision = "<a href=\"" + WORK + "/revision\">";
        typeset();
        assertHides(work(miles), press);
        decisions.decide(helen, his, "accept", WORDS);
        Response authors = work(miles);
        assertShows(authors, press);
        assertShows(authors, revision);
        assertShows(authors, "send its final copy");
        assertHides(work(helen), press);
        passed("yes", null);
        assertShows(work(miles), press);
        assertShows(work(miles), "Passed for press by its author");
        assertHides(work(miles), revision);
        assertShows(work(helen), press);
    }

    /** 5.1 */
    public void testThePageOfTheDecisionLeadsThere() throws Exception {
        String number = accepted();
        Response page = decision(miles, number);
        assertShows(page, "<a href=\"" + WORK + "/press\">");
        assertShows(page, "<a href=\"" + WORK + "/revision\">");
        assertHides(decision(helen, number), WORK + "/press\"");
        passed("yes", null);
        assertHides(decision(miles, number), WORK + "/press\"");
    }

    /** 3.1, 3.2, 3.4 */
    public void testTheFormOfRevisionTakesTheFinalCopy() throws Exception {
        accepted();
        Response form = revising(miles, "0001");
        assertEquals(200, form.getStatus());
        assertShows(form, "<h1>The final copy of The Speculative Public"
                          + "</h1>");
        assertShows(form, "this is its final copy");
        assertShows(form, "the final copy is what you send now");
        assertShows(form, "value=\"Send the final copy\"");
        assertHides(form, "name=\"reply\"");
        assertNotFound(revising(helen, "0001"));
        assertSendsTo(WORK, sent(miless(), "send", TITLE, null, null,
                                 files()));
        assertEquals(2, now().getRevisions().size());
        assertEquals("accepted", now().getState());
        assertEquals(0, rows("op_reply"));
        assertShows(pressing(miles, "0001"), "is waiting to be typeset");
        // Until it is passed, and not after.
        typeset();
        assertEquals(200, revising(miles, "0001").getStatus());
        passed("yes", null);
        assertNotFound(revising(miles, "0001"));
    }
}
