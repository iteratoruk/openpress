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
import org.openpress.journal.Correction;
import org.openpress.journal.Corrections;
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
 * The pages of correcting an article: the form, the correction and
 * the editors' answer, and what anybody then reads beside the
 * article.  The section numbers are those of the note
 * doc/correction.txt (CORRECT-1).
 */
public class CorrectionPagesTest extends TestCase {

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
    private Corrections corrections;
    private ProposeCorrection proposeCorrection;
    private ShowCorrection showCorrection;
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

    public CorrectionPagesTest(String name) {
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
            corrections = new Corrections(scratch.database());
            proposeCorrection = new ProposeCorrection(works, corrections,
                    publications, accounts, templates);
            showCorrection = new ShowCorrection(works, corrections,
                    publications, accounts, templates);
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
                    corrections,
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

    private static final String CORRECTION =
        "In Table 2 the subscribers of Leeds are given as 412.\r\n\r\nThe"
        + " figure is *421*.";

    private static final String CORRECTIONS = WORK + "/corrections/";

    private Response correcting(Account by, String method)
            throws Exception {
        return proposeCorrection.answer(browser(by, method,
                                                WORK + "/correction", "0001"));
    }

    /**
     * The form of correcting sent with one of its buttons and the
     * token of the page it was on.
     *
     * @param shown the hidden field "shown"; null for none
     */
    private Response corrected(Account by, String button, String words,
                               String shown) throws Exception {
        Request browser = browser(by, "POST", WORK + "/correction", "0001");
        Map sent = fields(new String[] {
                "token", hidden(proposeCorrection.answer(browser), "token"),
                button, "pressed", "words", words });
        if (shown != null) {
            sent.put("shown", shown);
        }
        return proposeCorrection.answer(browser.with(sent));
    }

    private Response correction(Account by, String number)
            throws Exception {
        return showCorrection.answer(browser(by, "GET", CORRECTIONS + number,
                "0001").with(fields(new String[] { "correction", number })));
    }

    /**
     * The form of answering a correction sent by somebody signed in,
     * with the token of the page it was on.
     *
     * @param answer null for neither chosen
     */
    private Response answered(Account by, String number, String answer,
                              String reason) throws Exception {
        Request browser = browser(by, "POST", CORRECTIONS + number, "0001")
                .with(fields(new String[] { "correction", number }));
        Map sent = fields(new String[] {
                "token", hidden(showCorrection.answer(browser), "token"),
                "reason", reason });
        if (answer != null) {
            sent.put("answer", answer);
        }
        return showCorrection.answer(browser.with(sent));
    }

    /** Miles proposes a correction of his article; its number. */
    private String proposed() {
        Correction correction = corrections.propose(miles, now(), CORRECTION);
        if (correction == null) {
            throw new IllegalStateException("not proposed");
        }
        return String.valueOf(correction.getAssertionNo());
    }

    /** 3.1 */
    public void testThePageOfCorrectingIsForAuthorAndEditorsOnceItIsPublished()
            throws Exception {
        passedForPress();
        assertNotFound(correcting(miles, "GET"));
        assertNotFound(correcting(helen, "GET"));
        issues.open(helen, stubbs, null, "2000");
        publications.publish(helen, now());
        Response page = correcting(miles, "GET");
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>Correct The Speculative Public</h1>");
        assertShows(page, "action=\"/works/1999.1/0001/correction\"");
        assertShows(page, "name=\"words\"");
        assertShows(page, "one of the editors of the article publishes it");
        // Shown first, and signed only then.
        assertHides(page, "name=\"sign\"");
        page = correcting(helen, "GET");
        assertEquals(200, page.getStatus());
        assertShows(page, "published as soon as you sign it");
        assertNotFound(correcting(frank, "GET"));
        assertNotFound(correcting(eileen, "GET"));
        assertNotFound(correcting(null, "GET"));
        assertNotFound(correcting(null, "POST"));
    }

    /** 3.2, 3.3, 3.5 */
    public void testACorrectionIsShownAsItWillReadAndSignedOnlyAsShown()
            throws Exception {
        published();
        Response page = corrected(miles, "show", "", null);
        assertShows(page, "Please write the correction here.");
        assertHides(page, "name=\"sign\"");
        page = corrected(miles, "show", CORRECTION, null);
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong>421</strong>");
        assertShows(page, "Miles McCarthy, the author of the article");
        assertShows(page, "name=\"sign\"");
        String shown = hidden(page, "shown");
        assert("no digest", shown != null && shown.length() == 40);
        assertEquals(0, rows("op_correction"));
        // Signed without having been shown: shown, and not signed.
        page = corrected(miles, "sign", CORRECTION, null);
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong>421</strong>");
        assertEquals(0, rows("op_correction"));
        // Changed since it was shown.
        page = corrected(miles, "sign", CORRECTION + "  And more.", shown);
        assertShows(page, "You have changed the correction since it was"
                          + " last shown to you");
        assertShows(page, "And more.");
        assertEquals(0, rows("op_correction"));
        // As it was shown: proposed, and not published.
        page = corrected(miles, "sign", CORRECTION, shown);
        assertEquals(1, rows("op_correction"));
        assertSendsTo(CORRECTIONS + scratch.found(
                "select max(assertion_no) from op_correction"), page);
        assertEquals(0, rows("op_correction_outcome"));
        assertHides(work(null), "421");
    }

    /** 3.4 */
    public void testWhileAProposalWaitsNoOtherIsTakenFromTheAuthor()
            throws Exception {
        published();
        // What the form would carry for another, as an editor is shown it.
        String shown = hidden(corrected(helen, "show", "Another.", null),
                              "shown");
        String number = proposed();
        Response page = correcting(miles, "GET");
        assertEquals(200, page.getStatus());
        assertShows(page, "href=\"/works/1999.1/0001/corrections/" + number
                          + "\"");
        assertHides(page, "name=\"words\"");
        corrected(miles, "sign", "Another.", shown);
        assertEquals(1, rows("op_correction"));
        // An editor's own does not wait on it.
        assertShows(correcting(helen, "GET"), "name=\"words\"");
    }

    /** 3.6 */
    public void testAnEditorsOwnCorrectionIsPublishedWhenItIsSigned()
            throws Exception {
        published();
        Response page = corrected(helen, "show", CORRECTION, null);
        assertShows(page, "<strong>421</strong>");
        assertShows(page, "Helen Cam, for the editors of The Stubbs Review");
        assertEquals(0, rows("op_correction"));
        page = corrected(helen, "sign", CORRECTION, hidden(page, "shown"));
        assertSendsTo(WORK, page);
        assertEquals("published", scratch.found(
                "select outcome from op_correction_outcome"));
        assertShows(work(null), "<strong>421</strong>");
    }

    /** 4.1 */
    public void testACorrectionNotPublishedIsForItsAuthorAndTheEditors()
            throws Exception {
        published();
        String number = proposed();
        Response page = correction(miles, number);
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>A correction of The Speculative Public</h1>");
        assertShows(page, "<strong>421</strong>");
        assertShows(page, "The editors have not answered it yet.");
        assertShows(page, "and to nobody else");
        assertHides(page, "name=\"answer\"");
        page = correction(helen, number);
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong>421</strong>");
        assertShows(page, "name=\"answer\"");
        assertShows(page, "action=\"/works/1999.1/0001/corrections/" + number
                          + "\"");
        assertNotFound(correction(frank, number));
        assertNotFound(correction(eileen, number));
        // A reader who is not signed in is asked to, whatever the
        // address.
        assertSendsTo("/sign-in", correction(null, number));
        assertSendsTo("/sign-in", correction(null, "999"));
        assertSendsTo("/sign-in", correction(null, "nine"));
        assertNotFound(correction(helen, "999"));
        assertNotFound(correction(helen, "nine"));
    }

    /** 4.2, 4.4, 5.1, 5.4 */
    public void testAnEditorPublishesAProposalAndAnybodyReadsIt()
            throws Exception {
        published();
        String number = proposed();
        // Not its author's to publish.
        answered(miles, number, "publish", "");
        assertEquals(0, rows("op_correction_outcome"));
        // Which of the two it is to be must be said.
        Response page = answered(helen, number, null, "");
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong class=\"refusal\">");
        assertEquals(0, rows("op_correction_outcome"));
        assertSendsTo(CORRECTIONS + number,
                      answered(helen, number, "publish", ""));
        assertEquals("published", scratch.found(
                "select outcome from op_correction_outcome"));
        page = correction(null, number);
        assertEquals(200, page.getStatus());
        assertShows(page, "Correction 1");
        assertShows(page, "<strong>421</strong>");
        assertShows(page, "Miles McCarthy, the author of the article");
        assertShows(page, "The Stubbs Review 1 (2000), no. 1");
        assertShows(page, "<a href=\"/works/1999.1/0001\">");
        assertHides(page, "name=\"answer\"");
        assertHides(page, "and to nobody else");
        assertHides(correction(helen, number), "name=\"answer\"");
        assertEquals(200, correction(frank, number).getStatus());
        // Answered once.
        answered(helen, number, "decline", "After all, no.");
        assertEquals(1, rows("op_correction_outcome"));
    }

    /** 4.2, 4.5 */
    public void testAProposalIsDeclinedWithWordsItsAuthorReads()
            throws Exception {
        published();
        String number = proposed();
        Response page = answered(helen, number, "decline", " ");
        assertEquals(200, page.getStatus());
        assertShows(page, "Please tell the author why");
        assertShows(page, "value=\"decline\" checked");
        assertEquals(0, rows("op_correction_outcome"));
        assertSendsTo(CORRECTIONS + number, answered(helen, number,
                "decline", "It changes the *argument* of section 3."));
        assertEquals("declined", scratch.found(
                "select outcome from op_correction_outcome"));
        page = correction(miles, number);
        assertEquals(200, page.getStatus());
        assertShows(page, "Helen Cam declined it");
        assertShows(page, "<strong>argument</strong>");
        // The way to propose another, for its author.
        assertShows(page, "href=\"/works/1999.1/0001/correction\"");
        page = correction(helen, number);
        assertShows(page, "<strong>argument</strong>");
        assertHides(page, "name=\"answer\"");
        assertHides(page, "href=\"/works/1999.1/0001/correction\"");
        assertSendsTo("/sign-in", correction(null, number));
        assertNotFound(correction(frank, number));
        assertHides(work(null), "421");
    }

    /** 5.2, 5.3, 5.6 */
    public void testTheArticleSaysItHasBeenCorrectedAndGivesEachCorrection()
            throws Exception {
        published();
        Response page = work(null);
        assertHides(page, "has been corrected");
        assertHides(page, "<h2><a name=\"corrections\">");
        String first = proposed();
        corrections.publish(helen, now(), Integer.parseInt(first));
        page = work(null);
        assertShows(page, "This article has been corrected");
        assertShows(page, "<a href=\"#corrections\">One correction</a> was"
                          + " published on ");
        // The PDF is as it was.
        assertShows(page, "does not have the correction in it");
        assertShows(page, "<h2><a name=\"corrections\">Corrections</a></h2>");
        assertShows(page, "<a href=\"/works/1999.1/0001/corrections/" + first
                          + "\">Correction 1</a>");
        assertShows(page, "<strong>421</strong>");
        assertShows(page, "Miles McCarthy, the author of the article");
        // The citation is as it was.
        assertShows(page, "The Stubbs Review 1 (2000), no. 1");
        corrections.correct(helen, now(),
                            "The second <table> is headed wrongly.");
        page = work(null);
        assertShows(page, "<a href=\"#corrections\">2 corrections</a> have"
                          + " been published, the last on ");
        assertShows(page, ">Correction 2</a>");
        assertShows(page, "The second &lt;table&gt; is headed wrongly.");
        assertShows(page, "Helen Cam, for the editors of The Stubbs Review");
        assert("not in the order of their numbers",
               page.getText().indexOf(">Correction 1</a>")
               < page.getText().indexOf(">Correction 2</a>"));
        // One that awaits its answer is not beside the article.
        corrections.propose(miles, now(), "Words not yet answered.");
        page = work(null);
        assertHides(page, "Words not yet answered.");
        assertShows(page, "2 corrections</a>");
    }

    /** 5.5 */
    public void testTheIssueSaysWhichOfItsArticlesHaveBeenCorrected()
            throws Exception {
        published();
        assertHides(issue("stubbs", "1", "1"), "Corrected since");
        corrections.correct(helen, now(), CORRECTION);
        assertShows(issue("stubbs", "1", "1"),
                    "Corrected since it was published.");
    }

    /** 5.7 */
    public void testTheRecordListsEveryCorrectionForAuthorAndEditorsAlone()
            throws Exception {
        // Frank Stenton returned a review, and so is shown the record.
        if (reviews.sign(frank, his, "accept", REPORT, "") == null) {
            throw new IllegalStateException("not reviewed");
        }
        published();
        String way = "href=\"/works/1999.1/0001/correction\"";
        assertShows(work(miles), way);
        assertShows(work(miles), "propose a correction");
        assertShows(work(helen), way);
        assertShows(work(frank), "The record of the paper");
        assertHides(work(frank), way);
        assertHides(work(null), way);
        String number = proposed();
        String it = "href=\"/works/1999.1/0001/corrections/" + number + "\"";
        assertShows(work(miles), it);
        assertShows(work(miles), "it awaits its answer");
        assertShows(work(helen), it);
        assertShows(work(helen), "it awaits its answer");
        assertHides(work(frank), it);
        assertHides(work(null), it);
        corrections.decline(helen, now(), Integer.parseInt(number), "No.");
        assertShows(work(miles), it);
        assertShows(work(miles), "it was declined");
        assertHides(work(frank), it);
        assertHides(work(null), it);
        String second = proposed();
        corrections.publish(helen, now(), Integer.parseInt(second));
        assertShows(work(helen), "it was published as correction 1");
    }
}
