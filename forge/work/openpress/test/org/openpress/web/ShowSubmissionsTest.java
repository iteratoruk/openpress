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
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Works;

/**
 * The list of what has been submitted to a journal, for its editors.
 * The section numbers are those of the note doc/editors.txt
 * (EDITOR-1).
 */
public class ShowSubmissionsTest extends TestCase {

    private Scratch scratch;
    private Journals journals;
    private Submissions submissions;
    private Typesettings typesettings;
    private ShowSubmissions action;
    private ShowAccount showAccount;
    private Account miles;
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
            Works works = new Works(scratch.database(),
                                    new FileStore(scratch.root()), "1999.1");
            submissions = new Submissions(scratch.database(), works);
            typesettings = new Typesettings(scratch.database(), works);
            Templates templates = new Templates(new File(
                    System.getProperty("module.directory"),
                    "web/WEB-INF/templates"),
                    new Binder(PostgresConverters.registry()));
            action = new ShowSubmissions(journals, submissions, accounts,
                                         typesettings, templates);
            showAccount = new ShowAccount(accounts, submissions, journals,
                    new org.openpress.journal.Reviews(scratch.database(), 2592000),
                    templates);
            journals.found("stubbs", "The Stubbs Review");
            journals.found("logic", "Oxford Logic Papers");
            miles = JournalsTest.open(scratch, accounts, "Miles McCarthy",
                                      "Miles.McCarthy@example.ac.uk");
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
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle(title);
        manuscript.addAuthor("Eileen Power", null);
        manuscript.addFile("medieval.tex", scratch.written("medieval.tex",
                "\\documentclass{article}\n"));
        submissions.submit(eileen, "stubbs", manuscript);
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
        assert(typeset, typeset.indexOf("proof typeset, 3 pages") > 0);
        assert(typeset.indexOf("proof typeset, 3 pages")
               < typeset.indexOf("</li>"));
        assert(failed, failed.indexOf("typesetting failed") > 0);
        assert(failed.indexOf("typesetting failed") < failed.indexOf("</li>"));
        assert(waiting, waiting.indexOf("waiting to be typeset") > 0);
        assert(waiting.indexOf("waiting to be typeset")
               < waiting.indexOf("</li>"));
    }

    /** 3.4 */
    public void testAJournalWithNothingSubmittedSaysSo() throws Exception {
        journals.appoint("logic", "Miles.McCarthy@example.ac.uk");
        Response page = asked(miles, "logic");
        assertShows(page, "<h1>Submissions to Oxford Logic Papers</h1>");
        assertShows(page, "Nothing has been submitted to Oxford Logic Papers");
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
