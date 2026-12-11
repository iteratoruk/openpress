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
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.bind.Binder;
import com.iterator.sql.PostgresConverters;
import com.iterator.template.Templates;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.journal.Decisions;
import org.openpress.journal.Issues;
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Listings;
import org.openpress.journal.Passings;
import org.openpress.journal.Publications;
import org.openpress.journal.Retractions;
import org.openpress.journal.Reviews;
import org.openpress.journal.Submissions;
import org.openpress.journal.Withholdings;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The list of what has been submitted to a journal, for its editors.
 * The section numbers are those of the note doc/editors.txt
 * (EDITOR-1), and of doc/editors-2.txt where EDITOR-2 is named.
 */
public class ShowSubmissionsTest extends TestCase {

    private Scratch scratch;
    private Journals journals;
    private Works works;
    private Submissions submissions;
    private Reviews reviews;
    private Decisions decisions;
    private Typesettings typesettings;
    private ShowSubmissions action;
    private ShowAccount showAccount;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account stranger;

    public ShowSubmissionsTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            Accounts accounts = new Accounts(scratch.database(), 259200);
            journals = new Journals(scratch.database());
            works = new Works(scratch.database(),
                              new FileStore(scratch.root()), "1999.1");
            submissions = new Submissions(scratch.database(), works);
            reviews = new Reviews(scratch.database(), 2592000);
            decisions = new Decisions(scratch.database());
            typesettings = new Typesettings(scratch.database(), works);
            Templates templates = new Templates(new File(
                    System.getProperty("module.directory"),
                    "web/WEB-INF/templates"),
                    new Binder(PostgresConverters.registry()));
            action = new ShowSubmissions(journals,
                    new Listings(scratch.database()), accounts, templates);
            showAccount = new ShowAccount(accounts, submissions, journals,
                                          reviews, templates);
            journals.found("stubbs", "The Stubbs Review");
            journals.found("logic", "Oxford Logic Papers");
            miles = JournalsTest.open(scratch, accounts, "Miles McCarthy",
                                      "Miles.McCarthy@example.ac.uk");
            helen = JournalsTest.open(scratch, accounts, "Helen Cam",
                                      "Helen.Cam@example.ac.uk");
            eileen = JournalsTest.open(scratch, accounts, "Eileen Power",
                                       "Eileen.Power@example.ac.uk");
            stranger = JournalsTest.open(scratch, accounts, "A. Stranger",
                                         "Stranger@example.invalid");
            journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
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

    private void submit(String title) {
        submit(eileen, title);
    }

    private void submit(Account by, String title) {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle(title);
        manuscript.addAuthor("Eileen Power", null);
        manuscript.addFile("medieval.tex", scratch.written("medieval.tex",
                "\\documentclass{article}\n"));
        submissions.submit(by, "stubbs", manuscript);
    }

    /** The work of that number as it now is. */
    private Work work(int number) {
        return works.find("1999.1/000" + number);
    }

    /** The part of the list under a heading; empty if there is none. */
    private static String part(String text, String heading) {
        int from = text.indexOf("<h2>" + heading + "</h2>");
        if (from < 0) {
            return "";
        }
        int to = text.indexOf("<h2>", from + 1);
        return to < 0 ? text.substring(from) : text.substring(from, to);
    }

    /** The line of the paper of that title, from the title on. */
    private String line(String text, String title) {
        int from = text.indexOf(title);
        assert("no \"" + title + "\" in:\n" + text, from >= 0);
        return text.substring(from, text.indexOf("</li>", from));
    }

    private void assertSays(String line, String words) {
        assert("no \"" + words + "\" in:\n" + line,
               line.indexOf(words) >= 0);
    }

    /** A typesetting of revision 1 of the work. */
    private void typeset(int workNo, String outcome) {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(workNo);
        typesetting.setRevisionNo(1);
        typesetting.setOutcome(outcome);
        if (Typesetting.TYPESET.equals(outcome)) {
            typesetting.setProof("medieval.pdf");
            typesetting.setPages(new Integer(3));
        } else {
            typesetting.setReason("TeX stopped at an error.");
        }
        typesettings.record(typesetting);
    }

    private static Request signedIn(Account by, String path) {
        Request browser = new Request("r", "GET", path, null);
        if (by != null) {
            SignedIn.signIn(browser.beginSession(), by);
        }
        return browser;
    }

    private Response asked(Account by, String code) {
        Map named = new HashMap();
        named.put("journal", code);
        return action.answer(signedIn(by, "/journals/" + code
                                          + "/submissions").with(named));
    }

    private void assertShows(Response response, String text) {
        assert("no \"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) >= 0);
    }

    private void assertNotFound(Response response) {
        assertEquals(404, response.getStatus());
        assertEquals(Response.notFound().getText(), response.getText());
    }

    /** 3.1, 3.2 */
    public void testTheListIsForTheJournalsEditorsOnly() throws Exception {
        submit("Medieval People");
        assertEquals(200, asked(miles, "stubbs").getStatus());
        assertNotFound(asked(null, "stubbs"));
        assertNotFound(asked(eileen, "stubbs"));
        assertNotFound(asked(stranger, "stubbs"));
        journals.appoint("logic", "Stranger@example.invalid");
        assertNotFound(asked(stranger, "stubbs"));
        assertNotFound(asked(miles, "bodleian"));
    }

    /** 3.3 */
    public void testEachLineSaysWhatWasSubmittedLatestFirst()
            throws Exception {
        submit("Medieval People");
        submit("The Wool Trade");
        Response page = asked(miles, "stubbs");
        assertShows(page, "<a href=\"/works/1999.1/0001\">Medieval People</a>");
        assertShows(page, "<a href=\"/works/1999.1/0002\">The Wool Trade</a>");
        assertShows(page, "1999.1/0002, submitted by Eileen Power on ");
        String text = page.getText();
        assert("not the latest first:\n" + text,
               text.indexOf("The Wool Trade") < text.indexOf("Medieval People"));
    }

    /** 3.3; TYPESET-1, 6.3 */
    public void testEachLineSaysHowTheProofStands() throws Exception {
        submit("Medieval People");
        submit("The Wool Trade");
        submit("Eileen Power at Girton");
        typeset(1, Typesetting.TYPESET);
        typeset(2, Typesetting.FAILED);
        Response page = asked(miles, "stubbs");
        String text = page.getText();
        String typeset = text.substring(text.indexOf("Medieval People"));
        String failed = text.substring(text.indexOf("The Wool Trade"));
        String waiting = text.substring(text.indexOf("at Girton"));
        assert(typeset, typeset.indexOf("Proof typeset, 3 pages.") > 0);
        assert(typeset.indexOf("Proof typeset, 3 pages.")
               < typeset.indexOf("</li>"));
        assert(failed, failed.indexOf("Typesetting failed.") > 0);
        assert(failed.indexOf("Typesetting failed.") < failed.indexOf("</li>"));
        assert(waiting, waiting.indexOf("Waiting to be typeset.") > 0);
        assert(waiting.indexOf("Waiting to be typeset.")
               < waiting.indexOf("</li>"));
    }

    /** 3.4 */
    public void testAJournalWithNothingSubmittedSaysSo() throws Exception {
        journals.appoint("logic", "Miles.McCarthy@example.ac.uk");
        Response page = asked(miles, "logic");
        assertShows(page, "<h1>Submissions to Oxford Logic Papers</h1>");
        assertShows(page, "Nothing has been submitted to Oxford Logic Papers");
        // EDITOR-2, 4.5.
        assert(page.getText(), page.getText().indexOf("<h2>") < 0);
    }

    /** EDITOR-2, 4.2, 4.3 */
    public void testTheListIsDividedByWhoMustActNext() throws Exception {
        submit("Medieval People");
        submit("The Wool Trade");
        submit("Eileen Power at Girton");
        submit("The Paycockes of Coggeshall");
        submit("Thomas Betson");
        reviews.ask(miles, work(2), "F. M. Stenton", "F.Stenton@example.org");
        assert(decisions.decide(miles, work(3), "revise",
                                "Please shorten it.") != null);
        assert(decisions.decide(miles, work(4), "reject",
                                "It is not for us.") != null);
        String text = asked(miles, "stubbs").getText();
        int editors = text.indexOf("<h2>Waiting for the editors</h2>");
        int reviewers = text.indexOf("<h2>Waiting for reviewers</h2>");
        int authors = text.indexOf("<h2>Waiting for their authors</h2>");
        int finished = text.indexOf("<h2>Finished</h2>");
        assert(text, editors > 0 && reviewers > editors
                     && authors > reviewers && finished > authors);
        assert(text, text.indexOf("Your own papers") < 0);
        // Within a part the latest first.
        String theirs = part(text, "Waiting for the editors");
        assert(theirs, theirs.indexOf("Thomas Betson") > 0
               && theirs.indexOf("Medieval People")
                  > theirs.indexOf("Thomas Betson"));
        assert(theirs, theirs.indexOf("The Wool Trade") < 0);
        assert(part(text, "Waiting for reviewers").indexOf(
                "<a href=\"/works/1999.1/0002\">The Wool Trade</a>") > 0);
        assert(part(text, "Waiting for their authors").indexOf(
                "Eileen Power at Girton") > 0);
        assert(part(text, "Finished").indexOf(
                "The Paycockes of Coggeshall") > 0);
    }

    /** EDITOR-2, 4.2 */
    public void testThePartOfTheEditorsIsAlwaysThere() throws Exception {
        submit("Medieval People");
        reviews.ask(miles, work(1), "F. M. Stenton", "F.Stenton@example.org");
        Response page = asked(miles, "stubbs");
        assertShows(page, "<h2>Waiting for the editors</h2>");
        assertShows(page, "<p>No paper waits for the editors.</p>");
        String text = page.getText();
        assert(text, part(text, "Waiting for reviewers").indexOf(
                "Medieval People") > 0);
        assert(text, text.indexOf("Waiting for their authors") < 0);
        assert(text, text.indexOf("<h2>Finished</h2>") < 0);
    }

    /** EDITOR-2, 4.4 */
    public void testEachLineSaysHowThePaperStands() throws Exception {
        submit("Medieval People");
        submit("The Wool Trade");
        submit("Eileen Power at Girton");
        reviews.ask(miles, work(2), "F. M. Stenton", "F.Stenton@example.org");
        assert(decisions.decide(miles, work(3), "revise",
                                "Please shorten it.") != null);
        String text = asked(miles, "stubbs").getText();
        assertSays(line(text, "Medieval People"), "State: submitted.");
        assertSays(line(text, "Medieval People"), "Nobody is reviewing it.");
        assertSays(line(text, "The Wool Trade"), "Yet to answer: 1;"
                + " agreed and writing: 0; reviews returned: 0.");
        assertSays(line(text, "at Girton"), "State: awaiting revision.");
    }

    /** EDITOR-2, 4.4 */
    public void testALineFollowsAPaperThroughThePress() throws Exception {
        submit("Medieval People");
        typeset(1, Typesetting.TYPESET);
        assert(decisions.decide(miles, work(1), "accept",
                                "We shall be glad to publish it.") != null);
        String text = asked(miles, "stubbs").getText();
        String line = line(part(text, "Waiting for their authors"),
                           "Medieval People");
        assertSays(line, "State: accepted.");
        assertSays(line, "Its author has yet to pass it for press.");
        assertSays(line, "Proof typeset, 3 pages.");

        Passings passings = new Passings(scratch.database());
        assert(passings.pass(eileen, work(1), passings.typesetting(
                work(1)).getTypesettingNo()) != null);
        text = asked(miles, "stubbs").getText();
        line = line(part(text, "Waiting for the editors"), "Medieval People");
        assertSays(line, "State: passed for press.");
        assertSays(line, "To be published.");

        new Issues(scratch.database()).open(miles, journals.named("stubbs"),
                                            null, "2000");
        assert(new Publications(scratch.database()).publish(miles, work(1))
               != null);
        text = asked(miles, "stubbs").getText();
        line = line(part(text, "Finished"), "Medieval People");
        assertSays(line, "State: published.");
        assert("a proof in: " + line, line.indexOf("ypeset") < 0);
        assert(line, line.indexOf("Retracted.") < 0);

        assert(new Retractions(scratch.database()).retract(miles, work(1),
                "The editors retract it.") != null);
        new Withholdings(scratch.database()).withhold("1999.1/0001",
                "Withheld by the order of a court.");
        text = asked(miles, "stubbs").getText();
        line = line(part(text, "Finished"), "Medieval People");
        assertSays(line, "Retracted.");
        assertSays(line, "Its text is withheld.");
    }

    /** EDITOR-2, 3.4, 4.2; REVIEW-1, 6.3 */
    public void testOnesOwnPapersAreApartAndSayNothingOfReview()
            throws Exception {
        journals.appoint("stubbs", "Helen.Cam@example.ac.uk");
        submit(miles, "The Speculative Public");
        reviews.ask(helen, work(1), "F. M. Stenton", "F.Stenton@example.org");
        Response page = asked(miles, "stubbs");
        String his = page.getText();
        String own = line(part(his, "Your own papers"),
                          "The Speculative Public");
        assertSays(own, "State: submitted.");
        assertSays(own, "Waiting to be typeset.");
        assert(his, his.indexOf("Yet to answer") < 0);
        assert(his, his.indexOf("Waiting for reviewers") < 0);
        assertShows(page, "<p>No paper waits for the editors.</p>");
        String hers = asked(helen, "stubbs").getText();
        assert(hers, hers.indexOf("Your own papers") < 0);
        assert(hers, part(hers, "Waiting for reviewers").indexOf(
                "The Speculative Public") > 0);
    }

    /** 4 */
    public void testTheAccountPageListsTheJournalsOneEdits() throws Exception {
        journals.appoint("logic", "Miles.McCarthy@example.ac.uk");
        Response his = showAccount.answer(signedIn(miles, "/account"));
        assertShows(his, "<h2>Journals you edit</h2>");
        String text = his.getText();
        int logic = text.indexOf(
                "<a href=\"/journals/logic/submissions\">Oxford Logic Papers</a>");
        int stubbs = text.indexOf(
                "<a href=\"/journals/stubbs/submissions\">The Stubbs Review</a>");
        assert(text, logic > 0 && stubbs > logic);
        Response hers = showAccount.answer(signedIn(eileen, "/account"));
        assert(hers.getText(),
               hers.getText().indexOf("Journals you edit") < 0);
    }
}
