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
import org.openpress.citation.Citations;
import org.openpress.identity.Identities;
import org.openpress.journal.Retractions;
import org.openpress.journal.Withholdings;
import org.openpress.journal.Withdrawals;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The pages of identity: where the editors say who the authors of a
 * published article are, the byline of the article, and the page of
 * a person (note doc/identity.txt, IDENT-1, 5 to 7).
 */
public class IdentityPagesTest extends TestCase {

    private static final String WORK = "/works/1999.1/0001";
    private static final String AUTHORS = WORK + "/authors";
    private static final String PERSON = "/people/1999.2/0001";

    private Scratch scratch;
    private Works works;
    private Decisions decisions;
    private Typesettings typesettings;
    private Passings passings;
    private Publications publications;
    private Retractions retractions;
    private Identities identities;
    private FileStore store;
    private ShowWork showWork;
    private IdentifyAuthors identifyAuthors;
    private ShowPerson showPerson;
    private Account miles;
    private Account helen;
    private Work his;

    public IdentityPagesTest(String name) {
        super(name);
    }

    /**
     * The Stubbs Review, edited by Miles McCarthy and Helen Cam, with
     * an issue open, and a paper of his, 1999.1/0001, by "M.
     * McCarthy" and "A. N. Other" of Oxford.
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
            Issues issues = new Issues(scratch.database());
            publications = new Publications(scratch.database());
            retractions = new Retractions(scratch.database());
            identities = new Identities(scratch.database(), "1999.2");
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
                    new Withdrawals(scratch.database()),
                    retractions, new Withholdings(scratch.database()),
                    new Citations(scratch.database()), identities,
                    accounts, typesettings, templates);
            identifyAuthors = new IdentifyAuthors(works, submissions,
                    identities, accounts, templates);
            showPerson = new ShowPerson(identities, templates);
            journals.found("stubbs", "The Stubbs Review");
            Journal stubbs = journals.named("stubbs");
            miles = JournalsTest.open(scratch, accounts, "Miles McCarthy",
                                      "Miles.McCarthy@example.ac.uk");
            helen = JournalsTest.open(scratch, accounts, "Helen Cam",
                                      "Helen.Cam@example.ac.uk");
            journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
            journals.appoint("stubbs", "Helen.Cam@example.ac.uk");
            issues.open(helen, stubbs, null, "2000");
            Manuscript manuscript = new Manuscript();
            manuscript.setTitle("The Speculative Public");
            manuscript.setAbstract("What it says.");
            manuscript.addAuthor("M. McCarthy", null);
            manuscript.addAuthor("A. N. Other", "Oxford");
            manuscript.addFile("paper.tex", scratch.written("paper.tex",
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

    /** Typeset, accepted, passed for press and published. */
    private void published() {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(his.getWorkNo());
        typesetting.setRevisionNo(1);
        typesetting.setOutcome(Typesetting.TYPESET);
        typesetting.setProof("paper.pdf");
        typesetting.setPages(new Integer(3));
        store.store("typeset/" + typesetting.getTypesettingNo()
                    + "/paper.pdf", scratch.written("paper.pdf", "%PDF-1.2"));
        typesettings.record(typesetting);
        decisions.decide(helen, now(), "accept", "Gladly.");
        passings.pass(miles, now(), typesetting.getTypesettingNo());
        if (publications.publish(helen, now()) == null) {
            throw new IllegalStateException("not published");
        }
    }

    private static Map fields(String[] pairs) {
        Map fields = new HashMap();
        for (int i = 0; i < pairs.length; i += 2) {
            fields.put(pairs[i], pairs[i + 1]);
        }
        return fields;
    }

    private static Request browser(Account by, String method, String path) {
        Request browser = new Request("r", method, path, null);
        if (by != null) {
            SignedIn.signIn(browser.beginSession(), by);
        }
        return browser.with(fields(new String[] {
                "prefix", "1999.1", "number", "0001" }));
    }

    private static String hidden(Response page, String name) {
        String mark = "name=\"" + name + "\" value=\"";
        int at = page.getText().indexOf(mark);
        return page.getText().substring(at + mark.length(),
                page.getText().indexOf('"', at + mark.length()));
    }

    /** The page of the authors, asked for. */
    private Response authors(Account by) throws Exception {
        return identifyAuthors.answer(browser(by, "GET", AUTHORS));
    }

    /** One of its forms sent by Helen Cam, with the token of the page. */
    private Response identified(String place, String who, String handle,
                                String name) throws Exception {
        Request browser = browser(helen, "POST", AUTHORS);
        Map sent = fields(new String[] {
                "token", hidden(identifyAuthors.answer(browser), "token"),
                "place", place, "handle", handle, "name", name });
        if (who != null) {
            sent.put("who", who);
        }
        return identifyAuthors.answer(browser.with(sent));
    }

    private Response work(Account by) throws Exception {
        return showWork.answer(browser(by, "GET", WORK));
    }

    private Response person(String number) throws Exception {
        Request browser = new Request("r", "GET", "/people/1999.2/" + number,
                                      null);
        return showPerson.answer(browser.with(fields(new String[] {
                "prefix", "1999.2", "number", number })));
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

    private int rows(String table) throws Exception {
        return Integer.parseInt(scratch.found("select count(*) from "
                                              + table));
    }

    /** 7.1 */
    public void testTheEditorsOfAPublishedWorkAreShownItsAuthors()
            throws Exception {
        assertNotFound(authors(helen));
        published();
        Response page = authors(helen);
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>The authors of The Speculative Public</h1>");
        assertShows(page, "<h2>1. M. McCarthy</h2>");
        assertShows(page, "<h2>2. A. N. Other</h2>");
        assertShows(page, "<p>Identified with nobody yet.</p>");
        assertShows(page, "<form method=\"post\" action=\"" + AUTHORS
                          + "\">");
        assertShows(page, "<input type=\"hidden\" name=\"place\""
                          + " value=\"2\">");
        // The submitter is offered by name, and the name as written
        // for a new person.
        assertShows(page, "<label for=\"submitter1\">The person who"
                          + " submitted the paper</label>,\nMiles McCarthy"
                          + "</p>");
        assertShows(page, "name=\"name\" id=\"name2\" size=\"40\""
                          + " maxlength=\"200\" value=\"A. N. Other\">");
        // Its submitter is not one of its editors.
        assertNotFound(authors(miles));
        assertNotFound(authors(null));
        assertNotFound(identifyAuthors.answer(new Request("r", "GET",
                "/works/1999.1/0099/authors", null).with(fields(
                        new String[] { "prefix", "1999.1",
                                       "number", "0099" }))));
    }

    /** 7.2, 4.3 */
    public void testAnEditorIdentifiesAnAuthor() throws Exception {
        published();
        Response done = identified("1", "submitter", "", "M. McCarthy");
        assertEquals(302, done.getStatus());
        assertEquals(AUTHORS, done.getHeaders().get("Location"));
        Response page = authors(helen);
        assertShows(page, "<p>Now identified with <a href=\"" + PERSON
                          + "\">Miles McCarthy</a>, 1999.2/0001.</p>");
        assertShows(page, "<p>Identified with nobody yet.</p>");
        done = identified("2", "new", "", " Alan N. Other ");
        assertEquals(302, done.getStatus());
        page = authors(helen);
        assertShows(page, "<a href=\"/people/1999.2/0002\">Alan N. Other"
                          + "</a>, 1999.2/0002.</p>");
        assertHides(page, "nobody yet");
        assertEquals(2, rows("op_identification"));
    }

    /** 7.2, 4.4 */
    public void testWhatIsRefusedIsSaidBesideTheFormItWasTypedIn()
            throws Exception {
        published();
        Response page = identified("2", "handle", "1999.2/0077", "A. Other");
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong class=\"refusal\">No person here has"
                          + " that handle.</strong>");
        // What was typed is kept in the form of the second author,
        assertShows(page, "name=\"handle\" id=\"handle2\" size=\"20\""
                          + " value=\"1999.2/0077\">");
        assertShows(page, "id=\"name2\" size=\"40\" maxlength=\"200\""
                          + " value=\"A. Other\">");
        assertShows(page, "id=\"byhandle2\" value=\"handle\" checked>");
        // and the form of the first is as it was.
        assertShows(page, "name=\"handle\" id=\"handle1\" size=\"20\""
                          + " value=\"\">");
        assertShows(page, "id=\"name1\" size=\"40\" maxlength=\"200\""
                          + " value=\"M. McCarthy\">");
        assertHides(page, "id=\"byhandle1\" value=\"handle\" checked>");
        assertEquals(1, count(page.getText(), "class=\"refusal\""));
        // No choice at all.
        page = identified("1", null, "", "M. McCarthy");
        assertShows(page, "<strong class=\"refusal\">Please say who this"
                          + " author is.</strong>");
        assertEquals(0, rows("op_identification"));
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int at = text.indexOf(part); at >= 0;
                at = text.indexOf(part, at + 1)) {
            count++;
        }
        return count;
    }

    /** 7.2; WEB-2 */
    public void testAFormWithoutTheTokenOfThePageIdentifiesNothing()
            throws Exception {
        published();
        Response page = identifyAuthors.answer(
                browser(helen, "POST", AUTHORS).with(fields(new String[] {
                        "place", "1", "who", "submitter" })));
        assertEquals(200, page.getStatus());
        assertEquals(0, rows("op_identification"));
        // Nor does its submitter's.
        Request browser = browser(miles, "POST", AUTHORS);
        assertNotFound(identifyAuthors.answer(browser.with(fields(
                new String[] { "place", "1", "who", "submitter" }))));
    }

    /** 5.1 */
    public void testTheBylineLinksAnIdentifiedNameToItsPerson()
            throws Exception {
        published();
        Response page = work(null);
        assertShows(page, "<li>M. McCarthy</li>");
        assertShows(page, "<li>A. N. Other, Oxford</li>");
        identified("1", "submitter", "", "");
        identified("2", "new", "", "Alan N. Other");
        page = work(null);
        // The name stays as it was written.
        assertShows(page, "<li><a href=\"" + PERSON + "\">M. McCarthy</a>"
                          + "</li>");
        assertShows(page, "<li><a href=\"/people/1999.2/0002\">A. N. Other"
                          + "</a>, Oxford</li>");
    }

    /** 5.2 */
    public void testTheEditorsOfTheWorkAreShownTheWayToIdentify()
            throws Exception {
        published();
        assertShows(work(helen), "<a href=\"" + AUTHORS + "\">");
        assertHides(work(miles), AUTHORS);
        assertHides(work(null), AUTHORS);
    }

    /** 6.1 */
    public void testThePageOfAPersonListsTheirArticles() throws Exception {
        published();
        identified("1", "submitter", "", "");
        Response page = person("0001");
        assertEquals(200, page.getStatus());
        assertShows(page, "<title>Miles McCarthy - Open Press</title>");
        assertShows(page, "<h1>Miles McCarthy</h1>");
        assertShows(page, "Handle: 1999.2/0001");
        assertShows(page, "<li>M. McCarthy and A. N. Other, <cite><a href=\""
                          + WORK + "\">The Speculative Public</a></cite>,"
                          + " The Stubbs Review 1 (2000), no. 1.</li>");
        retractions.retract(helen, now(), "It cannot stand.");
        assertShows(person("0001"), "The Stubbs Review 1 (2000), no. 1."
                                    + " <strong>Retracted.</strong></li>");
    }

    /** 6.2 */
    public void testThereIsNoPageWithoutAnArticleToList() throws Exception {
        published();
        assertNotFound(person("0001"));
        identified("1", "new", "", "Michael McCarthy");
        assertEquals(200, person("0001").getStatus());
        assertNotFound(person("0002"));
        assertNotFound(person("one"));
        // Set aside: the handle stays given and leads nowhere.
        identified("1", "nobody", "", "");
        assertNotFound(person("0001"));
        // The prefix of the works is not that of people.
        Request browser = new Request("r", "GET", "/people/1999.1/0001",
                                      null);
        assertNotFound(showPerson.answer(browser.with(fields(new String[] {
                "prefix", "1999.1", "number", "0001" }))));
    }
}
