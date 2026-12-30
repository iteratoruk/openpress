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
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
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
    private Typesettings typesettings;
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
        typesettings = new Typesettings(scratch.database(), works);
        File templates = new File(System.getProperty("module.directory"),
                                  "web/WEB-INF/templates");
        action = new ShowWork(works, submissions,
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
                    accounts, typesettings,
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

    private Typesetting typeset(String outcome, String reason) {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(1);
        typesetting.setRevisionNo(1);
        typesetting.setOutcome(outcome);
        typesetting.setReason(reason);
        if (Typesetting.TYPESET.equals(outcome)) {
            typesetting.setProof("paper.pdf");
            typesetting.setPages(new Integer(3));
        }
        typesettings.record(typesetting);
        return typesetting;
    }

    /** TYPESET-1, 6.3 */
    public void testARevisionWaitingToBeTypeset() throws Exception {
        submitted(manuscript("On Small Particles"));
        assertShows(asked("1999.1", "0001"),
                    "Revision 1 is waiting to be typeset.");
    }

    /** TYPESET-1, 6.3, 6.4 */
    public void testTheProofIsOffered() throws Exception {
        submitted(manuscript("On Small Particles"));
        Typesetting typesetting = typeset(Typesetting.TYPESET, null);
        Response response = asked("1999.1", "0001");
        String at = "/works/1999.1/0001/typeset/"
                + typesetting.getTypesettingNo() + "/";
        assertShows(response, "<a href=\"" + at + "paper.pdf\">");
        assertShows(response, "3 pages");
        assertShows(response, "<a href=\"" + at + "typeset.log\">");
        assert(response.getText().indexOf("waiting") < 0);
    }

    /** TYPESET-1, 6.3: the latest is the one shown. */
    public void testWhyTypesettingFailed() throws Exception {
        submitted(manuscript("On Small Particles"));
        typeset(Typesetting.TYPESET, null);
        Typesetting failed = typeset(Typesetting.FAILED,
                "TeX stopped at an error: ! Undefined control sequence."
                + " (l.3 Some \\nosuch <words>)");
        Response response = asked("1999.1", "0001");
        assertShows(response, "<strong class=\"refusal\">TeX stopped at an"
                    + " error: ! Undefined control sequence. (l.3 Some"
                    + " \\nosuch &lt;words&gt;)</strong>");
        assertShows(response, "<a href=\"/works/1999.1/0001/typeset/"
                    + failed.getTypesettingNo() + "/typeset.log\">");
        assert(response.getText().indexOf("paper.pdf") < 0);
    }

    /** 2.6 */
    public void testTheBylineReadsAsASentence() {
        assertEquals("", ShowWork.after(0, 1));
        assertEquals(" and", ShowWork.after(0, 2));
        assertEquals("", ShowWork.after(1, 2));
        assertEquals(",", ShowWork.after(0, 3));
        assertEquals(" and", ShowWork.after(1, 3));
        assertEquals("", ShowWork.after(2, 3));
    }
}
