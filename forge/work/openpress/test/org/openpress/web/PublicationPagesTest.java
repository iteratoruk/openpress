/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 Open Press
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
import org.openpress.journal.Issue;
import org.openpress.journal.Issues;
import org.openpress.journal.Journal;
import org.openpress.journal.Passings;
import org.openpress.journal.Publications;
import org.openpress.journal.Revisions;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The pages of publication: the issues of a journal, the publishing
 * of a work, and what anybody may then read.  The section numbers
 * are those of the note doc/publication.txt (PUBLISH-1).
 */
public class PublicationPagesTest extends TestCase {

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
    private Issues issues;
    private Publications publications;
    private Journal stubbs;
    private OpenIssue openIssue;
    private ShowJournal showJournal;
    private ShowIssue showIssue;
    private ShowHome showHome;
    private PublishWork publishWork;
    private ShowTypeset showTypeset;
    private FileStore store;
    private AskReviewers askReviewers;
    private ShowWork showWork;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;

    public PublicationPagesTest(String name) {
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
            store = new FileStore(scratch.root());
            works = new Works(scratch.database(), store, "1999.1");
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
            issues = new Issues(scratch.database());
            publications = new Publications(scratch.database());
            openIssue = new OpenIssue(journals, issues, accounts, templates);
            showJournal = new ShowJournal(journals, issues, accounts,
                                          templates);
            showIssue = new ShowIssue(issues, publications, templates);
            showHome = new ShowHome(journals, templates);
            publishWork = new PublishWork(works, submissions, publications,
                                          passings, new org.openpress.journal.Withdrawals(scratch.database()),
                    accounts, templates);
            showTypeset = new ShowTypeset(works, submissions, publications,
                                          new org.openpress.journal.Withholdings(scratch.database()),
                    accounts, typesettings, store);
            askReviewers = new AskReviewers(works, reviews,
                    decisions, accounts, templates);
            showWork = new ShowWork(works, submissions, reviews,
                    decisions, revisions, new org.openpress.journal.Rounds(scratch.database()),
                    publications,
                    new org.openpress.journal.Corrections(scratch.database()),
                    new org.openpress.journal.Withdrawals(scratch.database()),
                    new org.openpress.journal.Retractions(scratch.database()),
                    new org.openpress.journal.Withholdings(scratch.database()),
                    new org.openpress.citation.Citations(scratch.database()),
                    new org.openpress.identity.Identities(scratch.database(),
                            "1999.2"),
                    accounts, typesettings, templates);
            journals.found("stubbs", "The Stubbs Review");
            stubbs = journals.named("stubbs");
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

    /**
     * A typesetting of the latest revision that made a proof, which
     * is in the store with its log.
     */
    private void typeset() {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(his.getWorkNo());
        typesetting.setRevisionNo(now().getRevisions().size());
        typesetting.setOutcome(Typesetting.TYPESET);
        typesetting.setProof("manias.pdf");
        typesetting.setPages(new Integer(3));
        String at = "typeset/" + typesetting.getTypesettingNo() + "/";
        store.store(at + "manias.pdf",
                    scratch.written("manias.pdf", "%PDF-1.2"));
        store.store(at + "typeset.log",
                    scratch.written("typeset.log", "This is pdfTeX"));
        typesettings.record(typesetting);
    }

    /** Typeset, accepted by Helen Cam, and passed for press by Miles. */
    private void passedForPress() {
        typeset();
        decisions.decide(helen, his, "accept", WORDS);
        if (passings.pass(miles, now(), passings.typesetting(now())
                                        .getTypesettingNo()) == null) {
            throw new IllegalStateException("not passed");
        }
    }

    /** And published by Helen Cam in volume 1, issue 1, of 2000. */
    private void published() {
        issues.open(helen, stubbs, null, "2000");
        passedForPress();
        if (publications.publish(helen, now()) == null) {
            throw new IllegalStateException("not published");
        }
    }

    /** A browser at a page of the journal, signed in or not. */
    private static Request reader(Account by, String method, String path,
                                  String[] named) {
        Request browser = new Request("r", method, path, null);
        if (by != null) {
            SignedIn.signIn(browser.beginSession(), by);
        }
        return browser.with(fields(named));
    }

    private Response opening(Account by, String code) throws Exception {
        return openIssue.answer(reader(by, "GET", "/journals/" + code
                + "/issues", new String[] { "journal", code }));
    }

    /**
     * The form of opening an issue sent by Helen Cam with the token
     * of the page it was on.
     *
     * @param next null for neither chosen
     */
    private Response opened(String next, String year) throws Exception {
        Request browser = reader(helen, "POST", "/journals/stubbs/issues",
                                 new String[] { "journal", "stubbs" });
        Map sent = fields(new String[] {
                "token", hidden(openIssue.answer(browser), "token"),
                "year", year });
        if (next != null) {
            sent.put("next", next);
        }
        return openIssue.answer(browser.with(sent));
    }

    private Response journal(Account by, String code) throws Exception {
        return showJournal.answer(reader(by, "GET", "/journals/" + code,
                                         new String[] { "journal", code }));
    }

    private Response issue(String code, String volume, String issue)
            throws Exception {
        return showIssue.answer(reader(null, "GET", "/journals/" + code + "/"
                + volume + "/" + issue, new String[] { "journal", code,
                "volume", volume, "issue", issue }));
    }

    private Response publishing(Account by, String method)
            throws Exception {
        return publishWork.answer(browser(by, method, WORK + "/publication",
                                          "0001"));
    }

    /** The button of that page pressed by Helen Cam, with its token. */
    private Response pressed() throws Exception {
        Request browser = browser(helen, "POST", WORK + "/publication",
                                  "0001");
        return publishWork.answer(browser.with(fields(new String[] {
                "token", hidden(publishWork.answer(browser), "token") })));
    }

    private Response file(Account by, String typesetting, String name) {
        return showTypeset.answer(browser(by, "GET", WORK + "/typeset/"
                + typesetting + "/" + name, "0001").with(fields(
                new String[] { "typesetting", typesetting, "name", name })));
    }

    private Response pressing(Account by) throws Exception {
        return passForPress.answer(browser(by, "GET", WORK + "/press",
                                           "0001"));
    }

    /** 3.1 */
    public void testThePageOfIssuesIsForTheEditorsOfTheJournal()
            throws Exception {
        assertEquals(200, opening(helen, "stubbs").getStatus());
        assertEquals(200, opening(miles, "stubbs").getStatus());
        assertNotFound(opening(eileen, "stubbs"));
        assertNotFound(opening(null, "stubbs"));
        assertNotFound(opening(helen, "nosuch"));
    }

    /** 3.2, 3.5 */
    public void testTheFirstIssueIsOpenedWithItsYear() throws Exception {
        Response page = opening(helen, "stubbs");
        assertShows(page, "<h1>The issues of The Stubbs Review</h1>");
        assertShows(page, "issue 1 of volume 1");
        assertHides(page, "name=\"next\"");
        assertShows(page, "<label for=\"year\">");
        assertSendsTo("/journals/stubbs", opened(null, "2000"));
        Issue first = issues.current(stubbs.getJournalNo());
        assertEquals(1, first.getVolume());
        assertEquals(1, first.getIssue());
        assertEquals(2000, first.getYear());
        assertEquals(helen.getPersonNo(), first.getOpenedBy());
    }

    /** 3.2, 3.4 */
    public void testTheNextIssueIsOneOfTwo() throws Exception {
        issues.open(helen, stubbs, null, "2000");
        Response page = opening(helen, "stubbs");
        assertShows(page, "volume 1, issue 1 (2000)");
        assertShows(page, "Articles in it so far: 0.");
        assertShows(page, "<input type=\"radio\" name=\"next\" id=\"issue\""
                          + " value=\"issue\">");
        assertShows(page, "<label for=\"issue\">Issue 2 of volume 1</label>");
        assertShows(page, "<input type=\"radio\" name=\"next\" id=\"volume\""
                          + " value=\"volume\">");
        assertShows(page, "<label for=\"volume\">Issue 1 of volume 2</label>");
        Response refused = opened(null, "2000");
        assertEquals(200, refused.getStatus());
        assertShows(refused, "<strong class=\"refusal\">Please say which of"
                             + " the two it is to be.");
        assertEquals(1, rows("op_issue"));
        assertSendsTo("/journals/stubbs", opened("volume", "2001"));
        Issue second = issues.current(stubbs.getJournalNo());
        assertEquals(2, second.getVolume());
        assertEquals(1, second.getIssue());
        assertEquals(2001, second.getYear());
    }

    /** 3.3; WEB-2, 6 */
    public void testAYearThatIsNoneIsRefused() throws Exception {
        Response refused = opened(null, "MM");
        assertEquals(200, refused.getStatus());
        assertShows(refused, "in four digits");
        assertShows(refused, "value=\"MM\"");
        assertEquals(0, rows("op_issue"));
        Request browser = reader(helen, "POST", "/journals/stubbs/issues",
                                 new String[] { "journal", "stubbs" });
        assertEquals(200, openIssue.answer(browser.with(fields(
                new String[] { "year", "2000" }))).getStatus());
        assertEquals(0, rows("op_issue"));
    }

    /** 4.1 */
    public void testThePageOfPublishingIsForTheEditorsOfAWorkPassedForPress()
            throws Exception {
        typeset();
        decisions.decide(helen, his, "accept", WORDS);
        assertNotFound(publishing(helen, "GET"));
        passings.pass(miles, now(),
                      passings.typesetting(now()).getTypesettingNo());
        assertEquals(200, publishing(helen, "GET").getStatus());
        assertNotFound(publishing(miles, "GET"));
        assertNotFound(publishing(frank, "GET"));
        assertSendsTo("/sign-in", publishing(null, "GET"));
        assertNotFound(publishWork.answer(browser(helen, "GET",
                "/works/1999.1/0002/publication", "0002")));
    }

    /** 4.2 */
    public void testThePageSaysWhatWillBePublishedAndWhere()
            throws Exception {
        issues.open(helen, stubbs, null, "2000");
        passedForPress();
        Response page = publishing(helen, "GET");
        assertShows(page, "<h1>Publish The Speculative Public</h1>");
        assertShows(page, "Miles McCarthy passed revision 1");
        assertShows(page, "<a href=\"" + WORK + "/typeset/1/manias.pdf\">");
        assertShows(page, "<a href=\"" + WORK + "/press\">");
        assertShows(page, "The Stubbs Review, volume 1 (2000), issue 1");
        assertShows(page, "cannot be undone");
        assertShows(page, "<input type=\"submit\" value=\"Publish it\">");
    }

    /** 4.3 */
    public void testWithoutAnOpenIssueNothingIsPublished() throws Exception {
        passedForPress();
        Response page = publishing(helen, "GET");
        assertEquals(200, page.getStatus());
        assertShows(page, "has no issue open");
        assertShows(page, "<a href=\"/journals/stubbs/issues\">");
        assertHides(page, "type=\"submit\"");
        assertEquals(200, publishing(helen, "POST").getStatus());
        assertEquals(0, rows("op_article"));
        assertEquals("passed for press", now().getState());
    }

    /** 4.4, 4.5, 4.6; WEB-2, 6 */
    public void testPublishedTheBrowserIsSentToTheArticle() throws Exception {
        issues.open(helen, stubbs, null, "2000");
        passedForPress();
        // Not without the token of the page.
        assertEquals(200, publishing(helen, "POST").getStatus());
        assertEquals(0, rows("op_article"));
        assertSendsTo(WORK, pressed());
        assertEquals(1, rows("op_article"));
        assertEquals("published", now().getState());
        assertEquals(1, publications.ofWork(his.getWorkNo()).getArticle());
        // And once published, anybody who comes here is sent there.
        assertSendsTo(WORK, publishing(helen, "GET"));
        assertSendsTo(WORK, publishing(frank, "GET"));
        assertEquals(1, rows("op_article"));
    }

    /** 4.1 */
    public void testThePageOfTheWorkLeadsItsEditorsToPublishIt()
            throws Exception {
        String link = "<a href=\"" + WORK + "/publication\">";
        typeset();
        decisions.decide(helen, his, "accept", WORDS);
        assertHides(work(helen), link);
        passings.pass(miles, now(),
                      passings.typesetting(now()).getTypesettingNo());
        assertShows(work(helen), link);
        assertHides(work(miles), link);
        issues.open(helen, stubbs, null, "2000");
        publications.publish(helen, now());
        assertHides(work(helen), link);
    }

    /** 5.1, 5.2 */
    public void testAnArticleIsShownToAnybody() throws Exception {
        issues.open(helen, stubbs, null, "2000");
        passedForPress();
        assertNotFound(work(null));
        publications.publish(helen, now());
        Response page = work(null);
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>The Speculative Public</h1>");
        assertShows(page, "<p class=\"byline\">\nMiles McCarthy"
                          + " (Wolfson College)\n</p>");
        assertShows(page, "<a href=\"/journals/stubbs\">The Stubbs Review</a>");
        assertShows(page, "volume 1 (2000)");
        assertShows(page, "<a href=\"/journals/stubbs/1/1\">issue 1</a>");
        assertShows(page, "no. 1");
        assertShows(page, "The Stubbs Review 1 (2000), no. 1");
        assertShows(page, "<dt>Cite it as</dt>");
        assertShows(page, "<dt>Handle</dt>\n<dd>1999.1/0001</dd>");
        // CITE-1, 5.2
        assertShows(page, "<a href=\"" + WORK + "/article.bib\">"
                          + "This reference for BibTeX</a>");
        assertShows(page, "<a href=\"" + WORK + "/typeset/1/manias.pdf\">"
                          + "Read the article as PDF, 3 pages</a>");
        assertShows(page, "Who bought railway shares in 1845.");
        assertShows(page, "<dt>Copyright</dt>\n<dd>&copy; 2000 its"
                          + " authors.");
        assertShows(page, "<a href=\"" + WORK + "/press\">");
        assertShows(page, "<dt>Dates</dt>\n<dd>Received ");
        assertShows(page, ", accepted ");
        assertShows(page, ", published ");
        assertEquals(200, work(frank).getStatus());
    }

    /** 5.4 */
    public void testThePublicIsShownNothingOfTheRecord() throws Exception {
        published();
        String[] kept = { "Submitted to", "State:", "History", "typeset.log",
                          "manias.tex", "/decisions/", "/reviewers",
                          "Revisions", "/rounds", "/publication" };
        Response open = work(null);
        // Frank Stenton agreed to review it and was not needed.
        Response other = work(frank);
        for (int i = 0; i < kept.length; i++) {
            assertHides(open, kept[i]);
            assertHides(other, kept[i]);
        }
        // Those who saw the record before see it still, beneath.
        Response authors = work(miles);
        assertShows(authors, "Read the article as PDF, 3 pages</a>");
        assertShows(authors, "Submitted to The Stubbs Review");
        assertShows(authors, "History");
        assertShows(authors, "/decisions/");
        assertShows(authors, "manias.tex");
        assertShows(work(helen), "/reviewers");
    }

    /** 5.3 */
    public void testThePdfOfTheArticleIsSentToAnybodyAndNothingElseIs()
            throws Exception {
        issues.open(helen, stubbs, null, "2000");
        // Typeset twice: the second proof is the one passed.
        typeset();
        passedForPress();
        assertNotFound(file(null, "2", "manias.pdf"));
        publications.publish(helen, now());
        Response pdf = file(null, "2", "manias.pdf");
        assertEquals(200, pdf.getStatus());
        assert("no file", pdf.getFile() != null);
        assertEquals(200, file(frank, "2", "manias.pdf").getStatus());
        assertNotFound(file(null, "2", "typeset.log"));
        assertNotFound(file(null, "1", "manias.pdf"));
        assertNotFound(file(frank, "1", "manias.pdf"));
        assertEquals(200, file(helen, "2", "typeset.log").getStatus());
        assertEquals(200, file(miles, "1", "manias.pdf").getStatus());
    }

    /** 5.5 */
    public void testThePassingOfAnArticleIsShownToAnybody() throws Exception {
        issues.open(helen, stubbs, null, "2000");
        passedForPress();
        assertSendsTo("/sign-in", pressing(null));
        assertShows(pressing(helen), "and to nobody else");
        publications.publish(helen, now());
        Response page = pressing(null);
        assertEquals(200, page.getStatus());
        assertShows(page, "<h2>The Terms of Publication</h2>");
        assertShows(page, "Miles McCarthy passed revision 1");
        assertShows(page, "is published on these terms");
        assertHides(page, "and to nobody else");
        assertEquals(200, pressing(frank).getStatus());
        // A work that is none is still a matter of signing in.
        assertSendsTo("/sign-in", passForPress.answer(browser(null, "GET",
                "/works/1999.1/0999/press", "0999")));
    }

    /** 6.1 */
    public void testTheFirstPageListsTheJournals() throws Exception {
        Response page = showHome.answer(new Request("r", "GET", "/", null));
        assertEquals(200, page.getStatus());
        assertShows(page, "<a href=\"/journals/stubbs\">The Stubbs Review</a>");
        assertShows(page, "<form method=\"get\" action=\"/search\">");
        assertShows(page, "<label for=\"words\">");
    }

    /** 6.2 */
    public void testAJournalListsItsIssuesForAnybody() throws Exception {
        Response none = journal(null, "stubbs");
        assertEquals(200, none.getStatus());
        assertShows(none, "<h1>The Stubbs Review</h1>");
        assertShows(none, "No issue of The Stubbs Review has been published"
                          + " yet.");
        published();
        issues.open(helen, stubbs, Issues.NEXT_ISSUE, "2000");
        Response page = journal(null, "stubbs");
        String first = "<a href=\"/journals/stubbs/1/1\">Volume 1, issue 1"
                       + " (2000)</a>";
        String second = "<a href=\"/journals/stubbs/1/2\">Volume 1, issue 2"
                        + " (2000)</a>";
        assertShows(page, first);
        assertShows(page, second);
        assert("the latest is not first", page.getText().indexOf(second)
                                          < page.getText().indexOf(first));
        assertShows(page, "the open issue");
        assertShows(page, "Articles: 1.");
        assertHides(page, "/journals/stubbs/issues");
        assertHides(page, "/journals/stubbs/submissions");
        assertHides(journal(eileen, "stubbs"), "/journals/stubbs/issues");
        Response editors = journal(miles, "stubbs");
        assertShows(editors, "<a href=\"/journals/stubbs/issues\">");
        assertShows(editors, "<a href=\"/journals/stubbs/submissions\">");
        assertNotFound(journal(null, "nosuch"));
    }

    /** 6.3 */
    public void testAnIssueListsItsArticlesForAnybody() throws Exception {
        issues.open(helen, stubbs, null, "2000");
        Response empty = issue("stubbs", "1", "1");
        assertEquals(200, empty.getStatus());
        assertShows(empty, "<h1>The Stubbs Review, volume 1, issue 1"
                           + " (2000)</h1>");
        assertShows(empty, "Nothing has been published in this issue yet.");
        passedForPress();
        publications.publish(helen, now());
        Response page = issue("stubbs", "1", "1");
        assertShows(page, "No. 1:");
        assertShows(page, "<a href=\"" + WORK + "\">The Speculative Public"
                          + "</a>");
        assertShows(page, "Miles McCarthy");
        assertShows(page, "3 pages");
        assertShows(page, "<a href=\"/journals/stubbs\">");
        assertNotFound(issue("stubbs", "1", "2"));
        assertNotFound(issue("stubbs", "x", "1"));
        assertNotFound(issue("stubbs", "1", ""));
        assertNotFound(issue("nosuch", "1", "1"));
    }
}
