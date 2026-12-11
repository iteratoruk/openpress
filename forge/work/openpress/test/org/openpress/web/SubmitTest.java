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
import com.iterator.web.Session;
import com.iterator.web.Upload;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.account.SignIns;
import org.openpress.files.FileStore;
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Submissions;
import org.openpress.work.RevisionFile;
import org.openpress.work.Revision;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The pages of submission and of a submitted work.  The section
 * numbers are those of the note doc/submission.txt (SUBMIT-1).  The
 * paper sent is the first the Stubbs Review had, in test/.../stubbs.
 */
public class SubmitTest extends TestCase {

    private Scratch scratch;
    private Accounts accounts;
    private Works works;
    private Submissions submissions;
    private Submit submit;
    private SignIn signIn;
    private ShowWork showWork;
    private ShowAccount showAccount;
    private Account miles;
    private Account eileen;
    private Account stranger;
    private File stubbs;

    public SubmitTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            accounts = new Accounts(scratch.database(), 259200);
            Journals journals = new Journals(scratch.database());
            works = new Works(scratch.database(),
                              new FileStore(scratch.root()), "1999.1");
            submissions = new Submissions(scratch.database(), works);
            Templates templates = new Templates(new File(
                    System.getProperty("module.directory"),
                    "web/WEB-INF/templates"),
                    new Binder(PostgresConverters.registry()));
            submit = new Submit(submissions, journals, accounts, templates);
            signIn = new SignIn(new SignIns(scratch.database(), 5, 900),
                                templates);
            showWork = new ShowWork(works, submissions,
                    new org.openpress.journal.Reviews(scratch.database(), 2592000),
                    new org.openpress.journal.Decisions(scratch.database()),
                    new org.openpress.journal.Revisions(scratch.database(), works),
                    new org.openpress.journal.Rounds(scratch.database()),
                    new org.openpress.journal.Publications(scratch.database()),
                    new org.openpress.journal.Corrections(scratch.database()),
                    new org.openpress.journal.Withdrawals(scratch.database()),
                    new org.openpress.journal.Retractions(scratch.database()),
                    new org.openpress.journal.Withholdings(scratch.database()),
                    new org.openpress.citation.Citations(scratch.database()),
                    new org.openpress.identity.Identities(scratch.database(),
                            "1999.2"),
                    accounts,
                    new org.openpress.typeset.Typesettings(scratch.database(),
                                                           works),
                    templates);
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
            stubbs = new File(System.getProperty("module.directory"),
                              "test/org/openpress/web/stubbs");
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

    /** A browser signed in to the account. */
    private static Request signedIn(Account account, String method) {
        Request browser = new Request("r", method, "/", null);
        SignedIn.signIn(browser.beginSession(), account);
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

    private void assertShows(Response response, String text) {
        assert("no \"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) >= 0);
    }

    private void assertSendsTo(String address, Response response) {
        assertEquals(response.getText(), 302, response.getStatus());
        assertEquals(address, response.getHeaders().get("Location"));
    }

    private static Map fields(String[] pairs) {
        Map fields = new HashMap();
        for (int i = 0; i < pairs.length; i += 2) {
            fields.put(pairs[i], pairs[i + 1]);
        }
        return fields;
    }

    private static Upload upload(String field, String name, File file) {
        return new Upload(field, name, null, file.length(), file);
    }

    private Map paperAsSent() {
        Map uploads = new HashMap();
        uploads.put("paper", upload("paper", "manias.tex",
                                    new File(stubbs, "manias.tex")));
        uploads.put("bibliography", upload("bibliography", "manias.bib",
                                           new File(stubbs, "manias.bib")));
        uploads.put("figure1", upload("figure1", "mania.eps",
                                      new File(stubbs, "mania.eps")));
        return uploads;
    }

    /** The form, sent by a browser signed in to the account. */
    private Response sent(Account by, String[] texts, Map uploads)
            throws Exception {
        Request browser = signedIn(by, "POST");
        Map all = fields(new String[] {
            "token", token(submit.answer(browser)),
            "journal", "stubbs",
            "title", "The Speculative Public",
            "abstract", "Who bought railway shares in 1845.",
            "byline", "Miles McCarthy\n" });
        all.putAll(fields(texts));
        return submit.answer(browser.with(all, uploads));
    }

    private int works() throws Exception {
        return Integer.parseInt(scratch.found("select count(*) from op_work"));
    }

    /** 4.1 */
    public void testAStrangerIsSentToSignInAndBackAgain() throws Exception {
        Request browser = new Request("r", "POST", "/", null);
        assertSendsTo("/sign-in", submit.answer(browser));
        Response signing = signIn.answer(browser.with(fields(new String[] {
            "token", token(signIn.answer(browser)),
            "address", "Eileen.Power@example.ac.uk",
            "password", "a password of some length" })));
        assertSendsTo("/submit", signing);
    }

    /** 4.1: only a path of this site. */
    public void testOnlyAPathOfThisSiteIsFollowed() throws Exception {
        String[] elsewhere = { "//elsewhere.example.com/", "http://x.example/",
                               "submit", "" };
        for (int i = 0; i < elsewhere.length; i++) {
            Request browser = new Request("r", "POST", "/", null);
            browser.beginSession().put("then", elsewhere[i]);
            Response signing = signIn.answer(browser.with(fields(
                    new String[] {
                        "token", token(signIn.answer(browser)),
                        "address", "Eileen.Power@example.ac.uk",
                        "password", "a password of some length" })));
            assertSendsTo("/account", signing);
        }
    }

    /** 4.2 */
    public void testTheForm() throws Exception {
        Response page = submit.answer(signedIn(eileen, "GET"));
        assertEquals(200, page.getStatus());
        assertShows(page, "<form method=\"post\" action=\"/submit\""
                    + " enctype=\"multipart/form-data\">");
        assertShows(page, "<option value=\"stubbs\">The Stubbs Review");
        assertShows(page, "<option value=\"logic\">Oxford Logic Papers");
        assertShows(page, "<label for=\"title\">");
        assertShows(page, "<label for=\"byline\">");
        assertShows(page, ">Eileen Power\n</textarea>");
        assertShows(page, "type=\"file\" name=\"paper\" id=\"paper\"");
        assertShows(page, "type=\"file\" name=\"bibliography\"");
        assertShows(page, "type=\"file\" name=\"figure3\"");
        assertEquals(32, token(page).length());
    }

    /** 4.3, 4.6 */
    public void testThePaperIsSubmitted() throws Exception {
        Response response = sent(miles, new String[] {
            "byline", "Miles McCarthy\n\n  Eileen Power \n" },
            paperAsSent());
        assertSendsTo("/works/1999.1/0001", response);
        Work work = works.find("1999.1/0001");
        Revision first = (Revision) work.getRevisions().get(0);
        assertEquals("The Speculative Public", first.getTitle());
        assertEquals(2, first.getByline().size());
        assertEquals(3, first.getFiles().size());
        String names = "";
        for (int i = 0; i < first.getFiles().size(); i++) {
            names += ((RevisionFile) first.getFiles().get(i)).getName() + " ";
        }
        assert(names, names.indexOf("manias.tex ") >= 0);
        assert(names, names.indexOf("manias.bib ") >= 0);
        assert(names, names.indexOf("mania.eps ") >= 0);
        assertEquals("stubbs", submissions.ofWork(work.getWorkNo())
                     .getJournalCode());
    }

    /** 4.2, 4.5 */
    public void testWhatIsMissingIsSaidBesideItsField() throws Exception {
        Response page = sent(eileen, new String[] {
            "title", " ", "byline", " \n " }, new HashMap());
        assertEquals(200, page.getStatus());
        assertShows(page, "Please give the title");
        assertShows(page, "Please give the name of at least one author");
        assertShows(page, "Please choose the LaTeX source");
        assertShows(page, "choose the files again");
        assertEquals(0, works());
    }

    /** 4.2 */
    public void testAJournalThereIsNot() throws Exception {
        Response page = sent(eileen, new String[] { "journal", "bodleian" },
                             paperAsSent());
        assertShows(page, "Please choose one of the journals");
        assertEquals(0, works());
    }

    /** 4.3 */
    public void testFilesAreNamedAsTheirFieldsRequire() throws Exception {
        File any = new File(stubbs, "mania.eps");
        Map uploads = new HashMap();
        uploads.put("paper", upload("paper", "manias.doc",
                                    new File(stubbs, "manias.tex")));
        uploads.put("bibliography", upload("bibliography", "refs.txt", any));
        uploads.put("figure1", upload("figure1", "map.gif", any));
        uploads.put("figure2", upload("figure2", "my map.eps", any));
        Response page = sent(eileen, new String[0], uploads);
        assertShows(page, "The LaTeX source must be a file whose name ends"
                    + " in .tex");
        assertShows(page, "must end in .bib");
        assertShows(page, "must end in .eps or .ps");
        assertShows(page, "my map.eps");
        assertEquals(0, works());
    }

    /** 4.3 */
    public void testTwoFilesOfOneName() throws Exception {
        File any = new File(stubbs, "mania.eps");
        Map uploads = paperAsSent();
        uploads.put("figure2", upload("figure2", "mania.eps", any));
        Response page = sent(eileen, new String[0], uploads);
        assertShows(page, "Two of the files are called mania.eps");
        assertEquals(0, works());
    }

    /** 4.4 */
    public void testThePaperMustBeLaTeX() throws Exception {
        Map uploads = new HashMap();
        uploads.put("paper", upload("paper", "manias.tex",
                scratch.written("word.tex", "<<Microsoft Word>>")));
        Response page = sent(eileen, new String[0], uploads);
        assertShows(page, "\\documentclass");
        uploads.put("paper", upload("paper", "manias.tex",
                                    scratch.written("empty.tex", "")));
        page = sent(eileen, new String[0], uploads);
        assertShows(page, "is empty");
        assertEquals(0, works());
    }

    /** 6.1, 6.2 */
    public void testWhoSeesTheWork() throws Exception {
        sent(eileen, new String[0], paperAsSent());
        Map named = fields(new String[] { "prefix", "1999.1",
                                          "number", "0001" });
        Response hers = showWork.answer(
                signedIn(eileen, "GET").with(named));
        assertEquals(200, hers.getStatus());
        assertShows(hers, "The Stubbs Review");
        assertShows(hers, "Eileen Power");
        assertEquals(200, showWork.answer(
                signedIn(miles, "GET").with(named)).getStatus());
        Response strangers = showWork.answer(
                signedIn(stranger, "GET").with(named));
        assertEquals(404, strangers.getStatus());
        assertEquals(Response.notFound().getText(), strangers.getText());
        assertEquals(404, showWork.answer(new Request("r", "GET",
                "/works/1999.1/0001", named)).getStatus());
    }

    /** 6.3 */
    public void testTheAccountListsTheSubmissions() throws Exception {
        sent(eileen, new String[0], paperAsSent());
        Response page = showAccount.answer(signedIn(eileen, "GET"));
        assertShows(page, "<a href=\"/works/1999.1/0001\">The Speculative"
                    + " Public</a>");
        assertShows(page, "The Stubbs Review");
        Response his = showAccount.answer(signedIn(stranger, "GET"));
        assert(his.getText(), his.getText().indexOf("Speculative") < 0);
    }
}
