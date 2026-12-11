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
import org.openpress.journal.Journal;
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Passings;
import org.openpress.journal.Publications;
import org.openpress.journal.Submissions;
import org.openpress.journal.Withholdings;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The references of an article on its page and as a file (note
 * doc/citation-2.txt, CITE-2, 6).
 */
public class ReferencePagesTest extends TestCase {

    private static final String WORK = "/works/1999.1/0001";

    private static final String REFERENCES =
        "@book{francis1851,\n"
        + "  author    = {John Francis},\n"
        + "  title     = {A History of the English Railway},\n"
        + "  publisher = {Longman, Brown, Green and Longmans},\n"
        + "  address   = {London},\n"
        + "  year      = {1851}\n"
        + "}\n"
        + "\n"
        + "@article{reed1975,\n"
        + "  author  = {Reed, M. C.},\n"
        + "  title   = {Railways {\\&} Capital},\n"
        + "  journal = {Economic History Review},\n"
        + "  year    = {1975}\n"
        + "}\n";

    private Scratch scratch;
    private Works works;
    private Decisions decisions;
    private Typesettings typesettings;
    private Passings passings;
    private Issues issues;
    private Publications publications;
    private FileStore store;
    private ShowWork showWork;
    private ShowReferences showReferences;
    private Withholdings withholdings;
    private Journal stubbs;
    private Account miles;
    private Account helen;
    private Work his;

    public ReferencePagesTest(String name) {
        super(name);
    }

    /**
     * The Stubbs Review, edited by Miles McCarthy and Helen Cam, and
     * a paper of his and another's, 1999.1/0001.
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
            decisions = new Decisions(scratch.database());
            typesettings = new Typesettings(scratch.database(), works);
            passings = new Passings(scratch.database());
            issues = new Issues(scratch.database());
            publications = new Publications(scratch.database());
            withholdings = new Withholdings(scratch.database());
            Templates templates = new Templates(new File(
                    System.getProperty("module.directory"),
                    "web/WEB-INF/templates"),
                    new Binder(PostgresConverters.registry()));
            showWork = new ShowWork(works, submissions,
                    new org.openpress.journal.Reviews(scratch.database(),
                                                      2592000),
                    decisions,
                    new org.openpress.journal.Revisions(scratch.database(),
                                                        works),
                    new org.openpress.journal.Rounds(scratch.database()),
                    publications,
                    new org.openpress.journal.Corrections(scratch.database()),
                    new org.openpress.journal.Withdrawals(scratch.database()),
                    new org.openpress.journal.Retractions(scratch.database()),
                    withholdings,
                    new org.openpress.citation.Citations(scratch.database()),
                    new org.openpress.identity.Identities(scratch.database(),
                            "1999.2"),
                    accounts, typesettings, templates);
            showReferences = new ShowReferences(works, publications,
                                                withholdings, typesettings);
            journals.found("stubbs", "The Stubbs Review");
            stubbs = journals.named("stubbs");
            miles = JournalsTest.open(scratch, accounts, "Miles McCarthy",
                                      "Miles.McCarthy@example.ac.uk");
            helen = JournalsTest.open(scratch, accounts, "Helen Cam",
                                      "Helen.Cam@example.ac.uk");
            journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
            journals.appoint("stubbs", "Helen.Cam@example.ac.uk");
            Manuscript manuscript = new Manuscript();
            manuscript.setTitle("The Speculative Public");
            manuscript.setAbstract("Who bought railway shares in 1845.");
            manuscript.addAuthor("Miles McCarthy", "Wolfson College");
            manuscript.addAuthor("Robert Kellaway, Oxford", null);
            manuscript.addFile("manias.tex", scratch.written("manias.tex",
                    "\\documentclass{article}\n"));
            his = submissions.submit(miles, "stubbs", manuscript);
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

    private Work now() {
        return works.find("1999.1/0001");
    }

    /**
     * Typeset, with or without references kept beside the proof,
     * accepted by Helen Cam, and passed for press by Miles.
     */
    private void passedForPress(boolean withReferences) {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(his.getWorkNo());
        typesetting.setRevisionNo(now().getRevisions().size());
        typesetting.setOutcome(Typesetting.TYPESET);
        typesetting.setProof("manias.pdf");
        typesetting.setPages(new Integer(3));
        String kept = "typeset/" + typesetting.getTypesettingNo() + "/";
        store.store(kept + "manias.pdf",
                    scratch.written("manias.pdf", "%PDF-1.2"));
        if (withReferences) {
            store.store(kept + "references.bib",
                        scratch.written("references.bib", REFERENCES));
        }
        typesettings.record(typesetting);
        decisions.decide(helen, his, "accept", "We should like to publish.");
        if (passings.pass(miles, now(), passings.typesetting(now())
                                        .getTypesettingNo()) == null) {
            throw new IllegalStateException("not passed");
        }
    }

    private void published(boolean withReferences) {
        issues.open(helen, stubbs, null, "2000");
        passedForPress(withReferences);
        if (publications.publish(helen, now()) == null) {
            throw new IllegalStateException("not published");
        }
    }

    /** A browser at an address of the work, signed in or not. */
    private Request browser(Account by, String path) {
        Request browser = new Request("r", "GET", path, null);
        if (by != null) {
            SignedIn.signIn(browser.beginSession(), by);
        }
        Map named = new HashMap();
        named.put("prefix", "1999.1");
        named.put("number", "0001");
        return browser.with(named);
    }

    private Response work(Account by) {
        return showWork.answer(browser(by, WORK));
    }

    private Response file(Account by) {
        return showReferences.answer(browser(by, WORK + "/references.bib"));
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

    /** 6.1, 6.2 */
    public void testThePageOfAnArticleListsItsReferences() {
        published(true);
        Response page = work(null);
        assertEquals(200, page.getStatus());
        assertShows(page, "<h2>References</h2>");
        assertShows(page, "<li>John Francis, <cite>A History of the English"
                          + " Railway</cite>, Longman, Brown, Green and"
                          + " Longmans, London, 1851.</li>");
        assertShows(page, "<li>M. C. Reed, <cite>Railways &amp; Capital"
                          + "</cite>, Economic History Review, 1975.</li>");
        assert(page.getText().indexOf("John Francis")
               < page.getText().indexOf("M. C. Reed"));
        assertShows(page, "<a href=\"" + WORK + "/references.bib\">"
                          + "These references for BibTeX</a>");
        // After the abstract and before what is said about the article.
        assert(page.getText().indexOf("<h2>Abstract</h2>")
               < page.getText().indexOf("<h2>References</h2>"));
        assert(page.getText().indexOf("<h2>References</h2>")
               < page.getText().indexOf("<h2>About this article</h2>"));
    }

    /** 6.2 */
    public void testTheFileOfReferencesIsGivenToAnybody() throws Exception {
        published(true);
        Response file = file(null);
        assertEquals(200, file.getStatus());
        assertEquals("text/plain", file.getContentType());
        java.io.FileReader from = new java.io.FileReader(file.getFile());
        StringBuffer sent = new StringBuffer();
        for (int c = from.read(); c >= 0; c = from.read()) {
            sent.append((char) c);
        }
        from.close();
        assertEquals(REFERENCES, sent.toString());
    }

    /** 6.1, 6.2 */
    public void testAnArticleWithoutReferencesHasNoListAndNoFile() {
        published(false);
        Response page = work(null);
        assertEquals(200, page.getStatus());
        assertHides(page, "References</h2>");
        assertHides(page, "references.bib");
        assertNotFound(file(null));
        assertNotFound(file(helen));
    }

    /** 6.2, 6.4 */
    public void testAPaperThatIsNotPublishedShowsNoReferences() {
        issues.open(helen, stubbs, null, "2000");
        passedForPress(true);
        assertNotFound(file(null));
        assertNotFound(file(miles));
        assertNotFound(file(helen));
        Response page = work(helen);
        assertEquals(200, page.getStatus());
        assertHides(page, "References</h2>");
        assertHides(page, "references.bib");
    }

    /** 6.3 */
    public void testTheReferencesOfAWithheldTextAreWithheld() {
        published(true);
        withholdings.withhold("1999.1/0001", "By order of the court.");
        Response page = work(null);
        assertEquals(200, page.getStatus());
        assertHides(page, "References</h2>");
        assertHides(page, "John Francis");
        assertHides(page, "references.bib");
        Response file = file(null);
        assertEquals(302, file.getStatus());
        assertEquals(WORK, file.getHeaders().get("Location"));
        assertEquals(302, file(helen).getStatus());
    }

    /** 6.2 */
    public void testNoWorkNoFile() {
        Request browser = new Request("r", "GET",
                "/works/1999.1/0099/references.bib", null);
        Map named = new HashMap();
        named.put("prefix", "1999.1");
        named.put("number", "0099");
        assertNotFound(showReferences.answer(browser.with(named)));
    }
}
