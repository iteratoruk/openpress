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
import org.openpress.journal.ReviewRequest;
import org.openpress.journal.Revisions;
import org.openpress.journal.Rounds;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The pages of the second round of review.  The section numbers are
 * those of the note doc/round.txt (ROUND-1).
 */
public class RoundPagesTest extends TestCase {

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
    private Rounds rounds;
    private ShowRounds showRounds;
    private WriteReview writeReview;
    private AskReviewers askReviewers;
    private ShowWork showWork;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;

    public RoundPagesTest(String name) {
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
            rounds = new Rounds(scratch.database());
            showRounds = new ShowRounds(works, rounds, accounts, templates);
            writeReview = new WriteReview(works, reviews, rounds, accounts,
                                          templates);
            askReviewers = new AskReviewers(works, reviews,
                    decisions, accounts, templates);
            showWork = new ShowWork(works, submissions, reviews,
                    decisions, revisions, rounds,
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

    /**
     * The first round: Frank Stenton reviews the paper (Eileen Power
     * does not), Helen Cam asks for revision, and Miles sends it
     * again.
     */
    private void firstRound() throws Exception {
        reviews.sign(frank, his, "reject", REPORT, "I know the author.");
        decided();
        revised();
    }

    /** Asked by Helen Cam to review the paper as it now is, and agreeing. */
    private void joins(Account who, String name, String address)
            throws Exception {
        reviews.ask(helen, now(), name, address);
        String token = (String) ObjectLiteral.read(scratch.found(
                "select body from job where sequence ="
                + " (select max(sequence) from job)")).get("token");
        if (reviews.answer(token, who, true) == null) {
            throw new IllegalStateException("could not agree");
        }
    }

    private Response earlier(Account by) throws Exception {
        return showRounds.answer(browser(by, "GET", WORK + "/rounds",
                                         "0001"));
    }

    private Response writing(Account by) throws Exception {
        return writeReview.answer(browser(by, "GET", WORK + "/review",
                                          "0001"));
    }

    private Response reviewers(Account by) throws Exception {
        return askReviewers.answer(browser(by, "GET", WORK + "/reviewers",
                                           "0001"));
    }

    /** The button of the reviewers' page, pressed by Helen Cam. */
    private Response pressed(String requestNo, boolean withToken)
            throws Exception {
        Request browser = browser(helen, "POST", WORK + "/reviewers",
                                  "0001");
        Map sent = fields(new String[] { "again", requestNo });
        if (withToken) {
            sent.put("token", hidden(askReviewers.answer(browser), "token"));
        }
        return askReviewers.answer(browser.with(sent));
    }

    private List requests() {
        return reviews.ofWork(his.getWorkNo());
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

    /** 5.2, 5.3 */
    public void testThePageIsForReviewersOfTheRevisedPaperAndItsEditors()
            throws Exception {
        assertNotFound(earlier(helen));
        firstRound();
        assertEquals(200, earlier(helen).getStatus());
        assertNotFound(earlier(frank));
        assertNotFound(earlier(eileen));
        assertNotFound(earlier(miles));
        assertNotFound(earlier(null));
        joins(eileen, "Eileen Power", "E.Power@example.org");
        assertEquals(200, earlier(eileen).getStatus());
        assertNotFound(showRounds.answer(browser(helen, "GET",
                "/works/1999.1/0002/rounds", "0002")));
    }

    /** 5.1, 5.2 */
    public void testThePageGivesTheReportsAndTheReplyAndNothingElse()
            throws Exception {
        firstRound();
        joins(eileen, "Eileen Power", "E.Power@example.org");
        Response page = earlier(eileen);
        assertShows(page, "<h1>The earlier rounds of " + TITLE + "</h1>");
        assertShows(page, "<a href=\"" + WORK + "\">1999.1/0001</a>");
        assertShows(page, "<h2>Revision 1</h2>");
        assertShows(page, "<h3>Report 1</h3>");
        assertShows(page, "<p>This is a <strong>careful</strong> paper.</p>");
        assertShows(page, "<h3>The author's reply</h3>");
        assertShows(page, "revision 2");
        assertShows(page, "<p>I have <em>not</em> cut the third section.</p>");
        // Not who wrote the report, what it recommended, its note, or
        // what the editors wrote to the author.
        assertHides(page, "Stenton");
        assertHides(page, "reject");
        assertHides(page, "I know the author");
        assertHides(page, "We should like to publish");
        assertHides(page, "/reviews/");
        assertHides(page, "/decisions/");
        assertHides(page, "/replies/");
    }

    /** 5.4 */
    public void testThePageOfTheWorkLeadsThereForWhoeverHasSomethingToRead()
            throws Exception {
        String link = "<a href=\"" + WORK + "/rounds\">";
        assertHides(work(helen), link);
        assertHides(work(frank), link);
        firstRound();
        assertShows(work(helen), link);
        assertHides(work(frank), link);
        assertHides(work(miles), link);
        joins(eileen, "Eileen Power", "E.Power@example.org");
        assertShows(work(eileen), link);
    }

    /** 5.4, 5.5 */
    public void testThePageForWritingAReviewLeadsThere() throws Exception {
        String link = "<a href=\"" + WORK + "/rounds\">";
        Response first = writing(frank);
        assertEquals(200, first.getStatus());
        assertHides(first, link);
        assertShows(first, "whoever reviews a later version");
        firstRound();
        joins(eileen, "Eileen Power", "E.Power@example.org");
        assertShows(writing(eileen), link);
    }

    /** 5.5 */
    public void testAnAuthorIsToldThatReviewersReadTheReply()
            throws Exception {
        decided();
        assertShows(reviseWork.answer(browser(miles, "GET",
                WORK + "/revision", "0001")),
                "whoever reviews the revised paper");
    }

    /** 3.2 */
    public void testTheReviewersPageOffersToAskAnEarlierReviewerAgain()
            throws Exception {
        reviews.sign(frank, his, "reject", REPORT, null);
        assertHides(reviewers(helen), "name=\"again\"");
        decided();
        assertHides(reviewers(helen), "name=\"again\"");
        revised();
        Response page = reviewers(helen);
        int earlier = ((ReviewRequest) requests().get(0)).getRequestNo();
        assertShows(page, "name=\"again\" value=\"" + earlier + "\"");
        assertShows(page, "value=\"Ask F. M. Stenton again\"");
        assertShows(page, "F.Stenton@example.org");
        // Eileen Power agreed and returned nothing.
        assertHides(page, "Ask Eileen Power again");
    }

    /** 3.2, 3.3 */
    public void testTheButtonAsksThemAgain() throws Exception {
        firstRound();
        int before = requests().size();
        String earlier = String.valueOf(
                ((ReviewRequest) requests().get(0)).getRequestNo());
        assertSendsTo(WORK + "/reviewers", pressed(earlier, true));
        List after = requests();
        assertEquals(before + 1, after.size());
        ReviewRequest made = (ReviewRequest) after.get(after.size() - 1);
        assertEquals("F. M. Stenton", made.getName());
        assertEquals("F.Stenton@example.org", made.getAddress());
        assertEquals("asked", made.getStanding());
        assert("closed already", !made.isClosed());
        assertHides(reviewers(helen), "name=\"again\"");
    }

    /** 3.2; WEB-2, 6 */
    public void testTheButtonAsksNobodyElseAndNothingWithoutItsToken()
            throws Exception {
        firstRound();
        int before = requests().size();
        String hers = String.valueOf(
                ((ReviewRequest) requests().get(1)).getRequestNo());
        Response refused = pressed(hers, true);
        assertEquals(200, refused.getStatus());
        assertShows(refused, "cannot be asked again");
        assertEquals(before, requests().size());
        String earlier = String.valueOf(
                ((ReviewRequest) requests().get(0)).getRequestNo());
        Response twice = pressed(earlier, false);
        assertEquals(200, twice.getStatus());
        assertShows(twice, "sent already");
        assertEquals(before, requests().size());
        assertEquals(200, pressed("abc", true).getStatus());
        assertEquals(before, requests().size());
    }

    /** 6.1 */
    public void testEachRevisionHasItsProofOnThePageOfTheWork()
            throws Exception {
        typeset();
        firstRound();
        Response page = work(helen);
        assertShows(page, "<a href=\"" + WORK
                + "/typeset/1/manias.pdf\">Revision 1 as PDF, 3 pages</a>");
        assertHides(page, "Revision 2 as PDF");
        failed();
        assertHides(work(helen), "Revision 2 as PDF");
        typeset();
        assertShows(work(helen), "<a href=\"" + WORK
                + "/typeset/3/manias.pdf\">Revision 2 as PDF, 3 pages</a>");
        // And for a reviewer of the revised paper.
        joins(eileen, "Eileen Power", "E.Power@example.org");
        assertShows(work(eileen), "Revision 1 as PDF, 3 pages</a>");
    }
}
