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

import junit.framework.TestCase;

import com.iterator.bind.Binder;
import com.iterator.sql.PostgresConverters;
import com.iterator.template.Templates;
import com.iterator.web.Response;
import com.iterator.web.Request;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Submissions;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Works;

/**
 * The page of a work.  Section numbers are those of the note
 * doc/pages.txt.  The page is made from the template that is
 * shipped, web/WEB-INF/templates/work/show.html.
 */
public class ShowWorkTest extends TestCase {

    private Scratch scratch;
    private Works works;
    private Submissions submissions;
    private Account author;
    private ShowWork action;

    public ShowWorkTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
        works = new Works(scratch.database(), new FileStore(scratch.root()),
                          "1999.1");
        Accounts accounts = new Accounts(scratch.database(), 259200);
        submissions = new Submissions(scratch.database(), works);
        File templates = new File(System.getProperty("module.directory"),
                                  "web/WEB-INF/templates");
        action = new ShowWork(works, submissions, accounts,
                              new Templates(templates,
                                  new Binder(PostgresConverters.registry())));
        try {
            new Journals(scratch.database()).found("stubbs",
                                                   "The Stubbs Review");
            author = JournalsTest.open(scratch, accounts, "A. N. Fenwick",
                                       "Fenwick@example.ac.uk");
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    /** Submitted by the author, whose browser asks for its page. */
    private void submitted(Manuscript manuscript) {
        submissions.submit(author, "stubbs", manuscript);
    }

    protected void tearDown() {
        try {
            scratch.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private Manuscript manuscript(String title) {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle(title);
        manuscript.setAbstract("We find that they are <small>.");
        manuscript.addAuthor("A. N. Fenwick", "University of Oxford");
        manuscript.addAuthor("Siobhan O'Brien", null);
        manuscript.addFile("paper.tex",
                           scratch.written("upload1", "\\title{Particles}\n"));
        manuscript.addFile("figures/one.eps", scratch.written("upload2", "abc"));
        return manuscript;
    }

    private Response asked(String prefix, String number) throws Exception {
        java.util.Map named = new java.util.HashMap();
        named.put("prefix", prefix);
        named.put("number", number);
        Request browser = new Request("a1-7", "GET",
                "/works/" + prefix + "/" + number, named);
        SignedIn.signIn(browser.beginSession(), author);
        return action.answer(browser);
    }

    private void assertShows(Response response, String text) {
        assert("no \"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) >= 0);
    }

    /** 2.1, 2.2, 2.4 */
    public void testTheLatestRevisionOfTheWork() throws Exception {
        submitted(manuscript("On Small Particles & Waves"));
        Response response = asked("1999.1", "0001");
        assertEquals(200, response.getStatus());
        assertEquals("text/html", response.getContentType());
        assertShows(response, "<title>On Small Particles &amp; Waves - Open Press</title>");
        assertShows(response, "<h1>On Small Particles &amp; Waves</h1>");
        assertShows(response, "1999.1/0001");
        assertShows(response, "submitted");
        assertShows(response, "A. N. Fenwick");
        assertShows(response, "University of Oxford");
        assertShows(response, "Siobhan O&#39;Brien");
        assertShows(response, "We find that they are &lt;small&gt;.");
        assert(response.getText(),
               response.getText().indexOf("Fenwick")
               < response.getText().indexOf("Siobhan"));
    }

    /** 2.3 */
    public void testEveryRevisionAndTheHistory() throws Exception {
        submitted(manuscript("On Small Particles"));
        works.revise("1999.1/0001", manuscript("On Very Small Particles"));
        Response response = asked("1999.1", "0001");
        assertShows(response, "<h1>On Very Small Particles</h1>");
        assertShows(response, "Revision 2");
        assertShows(response, "Revision 1");
        assert(response.getText(),
               response.getText().indexOf("Revision 2")
               < response.getText().indexOf("Revision 1"));
        assertShows(response, "paper.tex");
        assertShows(response, "figures/one.eps");
        assertShows(response, "revised");
        assert(response.getText(),
               response.getText().lastIndexOf("submitted")
               < response.getText().lastIndexOf("revised"));
    }

    /** 2.5 */
    public void testNoSuchWork() throws Exception {
        submitted(manuscript("On Small Particles"));
        assertEquals(404, asked("1999.1", "0002").getStatus());
        assertEquals(404, asked("1998.4", "0001").getStatus());
        assertEquals(404, asked("1999.1", "1").getStatus());
        assertEquals(404, asked("1999.1", "o'brien").getStatus());
    }
}
