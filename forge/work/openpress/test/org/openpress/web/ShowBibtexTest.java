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

import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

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
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The entry of an article for BibTeX as a page (note
 * doc/citation.txt, CITE-1, 5).
 */
public class ShowBibtexTest extends TestCase {

    private static final String ENTRY = "/works/1999.1/0001/article.bib";

    private Scratch scratch;
    private Works works;
    private Decisions decisions;
    private Typesettings typesettings;
    private Passings passings;
    private Issues issues;
    private Publications publications;
    private FileStore store;
    private ShowBibtex showBibtex;
    private Journal stubbs;
    private Account miles;
    private Account helen;
    private Work his;

    public ShowBibtexTest(String name) {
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
            showBibtex = new ShowBibtex(works, publications);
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

    /** Typeset, accepted by Helen Cam, and passed for press by Miles. */
    private void passedForPress() {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(his.getWorkNo());
        typesetting.setRevisionNo(now().getRevisions().size());
        typesetting.setOutcome(Typesetting.TYPESET);
        typesetting.setProof("manias.pdf");
        typesetting.setPages(new Integer(3));
        store.store("typeset/" + typesetting.getTypesettingNo()
                    + "/manias.pdf",
                    scratch.written("manias.pdf", "%PDF-1.2"));
        typesettings.record(typesetting);
        decisions.decide(helen, his, "accept", "We should like to publish.");
        if (passings.pass(miles, now(), passings.typesetting(now())
                                        .getTypesettingNo()) == null) {
            throw new IllegalStateException("not passed");
        }
    }

    /** A browser at the entry, signed in or not. */
    private Response entry(Account by) {
        Request browser = new Request("r", "GET", ENTRY, null);
        if (by != null) {
            SignedIn.signIn(browser.beginSession(), by);
        }
        Map named = new HashMap();
        named.put("prefix", "1999.1");
        named.put("number", "0001");
        return showBibtex.answer(browser.with(named));
    }

    private void assertNotFound(Response response) {
        assertEquals(404, response.getStatus());
        assertEquals(Response.notFound().getText(), response.getText());
    }

    /** 5.1 */
    public void testTheEntryOfAnArticleIsGivenToAnybody() {
        issues.open(helen, stubbs, null, "2000");
        passedForPress();
        if (publications.publish(helen, now()) == null) {
            throw new IllegalStateException("not published");
        }
        Response entry = entry(null);
        assertEquals(200, entry.getStatus());
        assertEquals("text/plain", entry.getContentType());
        assertEquals("@article{1999.1/0001,\n"
                     + "  author  = {Miles McCarthy and"
                     + " {Robert Kellaway, Oxford}},\n"
                     + "  title   = {{The Speculative Public}},\n"
                     + "  journal = {The Stubbs Review},\n"
                     + "  volume  = {1},\n"
                     + "  number  = {1},\n"
                     + "  year    = {2000},\n"
                     + "  note    = {Handle 1999.1/0001},\n"
                     + "  handle  = {1999.1/0001}\n"
                     + "}\n",
                     entry.getText());
        assertEquals(entry.getText(), entry(helen).getText());
    }

    /** 5.1 */
    public void testAPaperThatIsNotPublishedHasNoEntry() {
        issues.open(helen, stubbs, null, "2000");
        passedForPress();
        assertNotFound(entry(null));
        assertNotFound(entry(miles));
        assertNotFound(entry(helen));
    }

    /** 5.1 */
    public void testNoWorkNoEntry() {
        Request browser = new Request("r", "GET",
                                      "/works/1999.1/0099/article.bib", null);
        Map named = new HashMap();
        named.put("prefix", "1999.1");
        named.put("number", "0099");
        assertNotFound(showBibtex.answer(browser.with(named)));
    }
}
