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
    private static final String CLAIM = WORK + "/claim";
    private static final String OBJECTION = AUTHORS + "/1/objection";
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
    private ClaimAuthorship claimAuthorship;
    private ObjectToAuthorship objectToAuthorship;
    private ClaimRecord claimRecord;
    private Account miles;
    private Account helen;
    private Account eileen;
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
            claimAuthorship = new ClaimAuthorship(works, identities,
                                                  accounts, templates);
            objectToAuthorship = new ObjectToAuthorship(works, identities,
                    accounts, templates);
            claimRecord = new ClaimRecord(identities, accounts, templates);
            journals.found("stubbs", "The Stubbs Review");
            Journal stubbs = journals.named("stubbs");
            miles = JournalsTest.open(scratch, accounts, "Miles McCarthy",
                                      "Miles.McCarthy@example.ac.uk");
            helen = JournalsTest.open(scratch, accounts, "Helen Cam",
                                      "Helen.Cam@example.ac.uk");
            eileen = JournalsTest.open(scratch, accounts, "Eileen Power",
                                       "Eileen.Power@example.ac.uk");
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
        press(accepted());
    }

    /** Typeset and accepted; the number of the proof. */
    private int accepted() {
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
        return typesetting.getTypesettingNo();
    }

    /** Passed for press and published. */
    private void press(int proof) {
        passings.pass(miles, now(), proof);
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
        // Whoever is neither its editor nor its submitter.
        assertNotFound(authors(eileen));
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
        // Nor does its submitter's propose anything, or a
        // stranger's do anything at all.
        page = identifyAuthors.answer(
                browser(miles, "POST", AUTHORS).with(fields(new String[] {
                        "place", "1", "who", "submitter" })));
        assertEquals(200, page.getStatus());
        assertEquals(0, rows("op_proposal"));
        assertNotFound(identifyAuthors.answer(
                browser(eileen, "POST", AUTHORS).with(fields(new String[] {
                        "place", "1", "who", "submitter" }))));
    }

    /** 5.1 */
    public void testTheBylineLinksAnIdentifiedNameToItsPerson()
            throws Exception {
        published();
        Response page = work(null);
        assertShows(page, "<p class=\"byline\">\nM. McCarthy and\n"
                          + "A. N. Other (Oxford)\n</p>");
        identified("1", "submitter", "", "");
        identified("2", "new", "", "Alan N. Other");
        page = work(null);
        // The name stays as it was written.
        assertShows(page, "<p class=\"byline\">\n<a href=\"" + PERSON
                          + "\">M. McCarthy</a> and\n"
                          + "<a href=\"/people/1999.2/0002\">A. N. Other"
                          + "</a> (Oxford)\n</p>");
    }

    /** 5.2 */
    public void testTheEditorsOfTheWorkAreShownTheWayToIdentify()
            throws Exception {
        published();
        assertShows(work(helen), "<a href=\"" + AUTHORS + "\">Say who its"
                                 + " authors are</a>");
        // Its submitter is led there to propose (IDENT-2, 3.6).
        assertShows(work(miles), "<a href=\"" + AUTHORS + "\">Tell the"
                                 + " editors who its authors are</a>");
        assertHides(work(miles), "Say who its authors are");
        assertHides(work(null), AUTHORS + "\"");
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

    /** One of the forms of the address sent, with the page's token. */
    private Response sent(Account by, String place, String who,
                          String handle, String name) throws Exception {
        Request browser = browser(by, "POST", AUTHORS);
        return identifyAuthors.answer(browser.with(fields(new String[] {
                "token", hidden(identifyAuthors.answer(browser), "token"),
                "place", place, "who", who, "handle", handle,
                "name", name })));
    }

    /** IDENT-2, 3.6, 3.1 */
    public void testTheSubmitterIsShownAPageOfTheirOwnOnceAccepted()
            throws Exception {
        assertNotFound(authors(miles));
        int proof = accepted();
        Response page = authors(miles);
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>The authors of The Speculative Public</h1>");
        assertShows(page, "<h2>1. M. McCarthy</h2>");
        assertShows(page, "<p>You have proposed nothing of this author"
                          + " yet.</p>");
        assertShows(page, "<label for=\"myself1\">Myself</label>");
        assertShows(page, "name=\"name\" id=\"name2\" size=\"40\""
                          + " maxlength=\"200\" value=\"A. N. Other\">");
        // A final copy would need it said again (3.3).
        assertShows(page, "If you send a final copy");
        // The editors have nothing to identify yet.
        assertNotFound(authors(helen));
        press(proof);
        assertEquals(200, authors(miles).getStatus());
        assertHides(authors(miles), "If you send a final copy");
    }

    /** IDENT-2, 3.2, 3.4 */
    public void testTheSubmitterProposes() throws Exception {
        accepted();
        Response done = sent(miles, "1", "submitter", "", "");
        assertEquals(302, done.getStatus());
        assertEquals(AUTHORS, done.getHeaders().get("Location"));
        assertShows(authors(miles), "<p>You have proposed yourself.</p>");
        sent(miles, "2", "new", "", "Alan N. Other");
        Response page = authors(miles);
        assertShows(page, "<p>You have proposed a person the press has no"
                          + " record of, to be written Alan N. Other.</p>");
        assertEquals(0, rows("op_identification"));
        page = sent(miles, "2", "handle", "1999.2/0077", "A. Other");
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong class=\"refusal\">No person here has"
                          + " that handle.</strong>");
        assertShows(page, "name=\"handle\" id=\"handle2\" size=\"20\""
                          + " value=\"1999.2/0077\">");
        assertEquals(2, rows("op_proposal"));
    }

    /** IDENT-2, 3.5 */
    public void testTheEditorsFormIsSetToWhatIsProposed() throws Exception {
        int proof = accepted();
        sent(miles, "1", "submitter", "", "");
        sent(miles, "2", "new", "", "Alan N. Other");
        press(proof);
        Response page = authors(helen);
        assertShows(page, "<p>Its submitter proposes themselves.</p>");
        assertShows(page, "id=\"submitter1\" value=\"submitter\" checked>");
        assertShows(page, "<p>Its submitter proposes a person the press has"
                          + " no record of, to be written Alan N. Other.</p>");
        assertShows(page, "id=\"asnew2\" value=\"new\" checked>");
        assertShows(page, "id=\"name2\" size=\"40\" maxlength=\"200\""
                          + " value=\"Alan N. Other\">");
        // What the editor types takes its place.
        page = identified("2", "handle", "1999.2/0077", "A. Other");
        assertShows(page, "id=\"byhandle2\" value=\"handle\" checked>");
        assertHides(page, "id=\"asnew2\" value=\"new\" checked>");
    }

    private Response claiming(Account by, String method) throws Exception {
        return claimAuthorship.answer(browser(by, method, CLAIM));
    }

    /** IDENT-2, 4.5 */
    public void testAReaderClaimsAName() throws Exception {
        assertNotFound(claiming(eileen, "GET"));
        published();
        // Whoever is not signed in is sent to sign in and back.
        Response page = claiming(null, "GET");
        assertEquals(302, page.getStatus());
        assertEquals("/sign-in", page.getHeaders().get("Location"));
        page = claiming(eileen, "GET");
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>Are you an author of The Speculative Public?"
                          + "</h1>");
        assertShows(page, "<h2>2. A. N. Other</h2>");
        assertShows(page, "<form method=\"post\" action=\"" + CLAIM + "\">");
        assertShows(page, "<input type=\"submit\" value=\"Author 2 is me\">");
        Request browser = browser(eileen, "POST", CLAIM);
        Response done = claimAuthorship.answer(browser.with(fields(
                new String[] {
                    "token", hidden(claimAuthorship.answer(browser), "token"),
                    "place", "2" })));
        assertEquals(302, done.getStatus());
        assertEquals(CLAIM, done.getHeaders().get("Location"));
        assertEquals(1, rows("op_claim"));
        page = claiming(eileen, "GET");
        assertShows(page, "<p>You have said so already; the editors have"
                          + " yet to answer.</p>");
        assertHides(page, "value=\"Author 2 is me\"");
        // The other name is not theirs to claim as well.
        assertShows(page, "<p>You have said that another author of this"
                          + " article is you.</p>");
        assertHides(page, "<form");
        // A form without the token claims nothing.
        page = claimAuthorship.answer(browser(helen, "POST", CLAIM).with(
                fields(new String[] { "place", "1" })));
        assertEquals(200, page.getStatus());
        assertEquals(1, rows("op_claim"));
    }

    /** IDENT-2, 4.3 */
    public void testTheEditorsFormOffersTheClaimant() throws Exception {
        published();
        assertHides(authors(helen), "claimant");
        identities.claim(eileen, now(), "2");
        Response page = authors(helen);
        assertShows(page, "<p>Eileen Power says that this author is them.");
        assertShows(page, "id=\"claimant2\" value=\"claimant\">");
        assertHides(page, "id=\"claimant1\"");
        Response done = identified("2", "claimant", "", "");
        assertEquals(302, done.getStatus());
        page = authors(helen);
        assertShows(page, "<p>Now identified with <a href=\"" + PERSON
                          + "\">Eileen Power</a>, 1999.2/0001.</p>");
        assertHides(page, "claimant");
    }

    /** IDENT-2, 4.5 */
    public void testAnArticleWithANameOfNobodyLeadsToTheClaim()
            throws Exception {
        published();
        assertShows(work(null), "<a href=\"" + CLAIM + "\">");
        identified("1", "submitter", "", "");
        assertShows(work(null), "<a href=\"" + CLAIM + "\">");
        identified("2", "new", "", "Alan N. Other");
        assertHides(work(null), CLAIM);
    }

    /** The address of objection for the first name, asked for or sent. */
    private Request objector(Account by, String method) {
        return browser(by, method, OBJECTION).with(fields(new String[] {
                "prefix", "1999.1", "number", "0001", "place", "1" }));
    }

    /** IDENT-2, 5.6, 5.2 */
    public void testAPersonObjectsAtAnAddressOfItsOwn() throws Exception {
        published();
        assertNotFound(objectToAuthorship.answer(objector(miles, "GET")));
        identified("1", "submitter", "", "");
        // Whoever is not signed in is sent to sign in and back.
        Response page = objectToAuthorship.answer(objector(null, "GET"));
        assertEquals(302, page.getStatus());
        assertEquals("/sign-in", page.getHeaders().get("Location"));
        assertNotFound(objectToAuthorship.answer(objector(eileen, "GET")));
        page = objectToAuthorship.answer(objector(miles, "GET"));
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>Not an author of The Speculative Public?"
                          + "</h1>");
        assertShows(page, "<blockquote><p>M. McCarthy</p></blockquote>");
        assertShows(page, "<form method=\"post\" action=\"" + OBJECTION
                          + "\">");
        assertShows(page, "<textarea name=\"words\" id=\"words\"");
        Request browser = objector(miles, "POST");
        Response done = objectToAuthorship.answer(browser.with(fields(
                new String[] {
                    "token", hidden(objectToAuthorship.answer(browser),
                                    "token"),
                    "prefix", "1999.1", "number", "0001", "place", "1",
                    "words", "It was my brother." })));
        assertEquals(302, done.getStatus());
        assertEquals(OBJECTION, done.getHeaders().get("Location"));
        assertEquals(1, rows("op_objection"));
        page = objectToAuthorship.answer(objector(miles, "GET"));
        assertShows(page, "the editors have yet to answer");
        assertHides(page, "<form");
        // Readers are not shown it meanwhile.
        assertShows(work(null), "\nM. McCarthy and\n");
        assertNotFound(person("0001"));
        // A form without the token objects to nothing.
        identified("2", "handle", "1999.2/0001", "");
        assertEquals(1, rows("op_objection"));
    }

    /** One of the editors' forms sent by Helen Cam with a reason. */
    private Response answered(String place, String who, String reason)
            throws Exception {
        Request browser = browser(helen, "POST", AUTHORS);
        return identifyAuthors.answer(browser.with(fields(new String[] {
                "token", hidden(identifyAuthors.answer(browser), "token"),
                "place", place, "who", who, "reason", reason })));
    }

    /** IDENT-2, 5.3, 5.4 */
    public void testAnEditorAnswersAnObjection() throws Exception {
        published();
        identified("1", "submitter", "", "");
        assertHides(authors(helen), "uphold");
        identities.object(miles, now(), "1", "It was my brother.");
        Response page = authors(helen);
        assertShows(page, "<strong>Miles McCarthy says that this is not"
                          + " them.</strong>");
        assertShows(page, "<blockquote><p>It was my brother.</p>"
                          + "</blockquote>");
        assertShows(page, "id=\"uphold1\" value=\"uphold\">");
        assertHides(page, "id=\"uphold2\"");
        page = answered("1", "uphold", "  ");
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong class=\"refusal\">Please give the reason,"
                          + " which the person is told.</strong>");
        assertShows(page, "id=\"uphold1\" value=\"uphold\" checked>");
        Response done = answered("1", "uphold", "He signed the terms.");
        assertEquals(302, done.getStatus());
        // It is shown again, and the person reads why.
        assertShows(work(null), "<a href=\"" + PERSON
                                + "\">M. McCarthy</a> and\n");
        assertHides(authors(helen), "uphold");
        page = objectToAuthorship.answer(objector(miles, "GET"));
        assertShows(page, "The editors have upheld it");
        assertShows(page, "<blockquote><p>He signed the terms.</p>"
                          + "</blockquote>");
        assertHides(page, "<form");
    }

    /** IDENT-2, 5.6 */
    public void testTheClaimPageLeadsAnIdentifiedReaderToTheObjection()
            throws Exception {
        published();
        identified("1", "submitter", "", "");
        assertShows(claiming(miles, "GET"), "<a href=\"" + OBJECTION
                                            + "\">");
        assertHides(claiming(eileen, "GET"), OBJECTION);
    }

    /** The address at which the record of a handle is claimed. */
    private Request claimant(Account by, String method, String number) {
        Request browser = new Request("r", method, "/people/1999.2/"
                                      + number + "/claim", null);
        if (by != null) {
            SignedIn.signIn(browser.beginSession(), by);
        }
        return browser.with(fields(new String[] {
                "prefix", "1999.2", "number", number }));
    }

    /** IDENT-2, 6.4 */
    public void testThePageOfARecordWithoutAnAccountLeadsToItsClaim()
            throws Exception {
        published();
        identified("2", "new", "", "Alan N. Other");
        identified("1", "submitter", "", "");
        assertShows(person("0001"), "<a href=\"" + PERSON + "/claim\">");
        // The record of Miles McCarthy has his account; only the
        // holder of another account is led to claim it (IDENT-3,
        // 5.1, 8.4).
        assertEquals(200, person("0002").getStatus());
        assertHides(person("0002"), "The editors made this record");
        assertShows(person("0002"), "you hold another account");
    }

    /** IDENT-2, 6.1, 6.2, 6.4 */
    public void testAReaderClaimsARecordAndAnEditorAnswers()
            throws Exception {
        published();
        assertNotFound(claimRecord.answer(claimant(eileen, "GET", "0001")));
        identified("2", "new", "", "Alan N. Other");
        // Whoever is not signed in is sent to sign in and back.
        Response page = claimRecord.answer(claimant(null, "GET", "0001"));
        assertEquals(302, page.getStatus());
        assertEquals("/sign-in", page.getHeaders().get("Location"));
        page = claimRecord.answer(claimant(eileen, "GET", "0001"));
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>Is Alan N. Other you?</h1>");
        assertShows(page, "<form method=\"post\" action=\"" + PERSON
                          + "/claim\">");
        assertShows(page, "<input type=\"submit\" value=\"This record is"
                          + " me\">");
        Request browser = claimant(eileen, "POST", "0001");
        Response done = claimRecord.answer(browser.with(fields(new String[] {
                "token", hidden(claimRecord.answer(browser), "token"),
                "prefix", "1999.2", "number", "0001" })));
        assertEquals(302, done.getStatus());
        assertEquals(PERSON + "/claim", done.getHeaders().get("Location"));
        assertEquals(1, rows("op_record_claim"));
        page = claimRecord.answer(claimant(eileen, "GET", "0001"));
        assertShows(page, "<p>You have said so already; the editors have"
                          + " yet to answer.</p>");
        assertHides(page, "<form");
        // An editor of the article the record stands in answers.
        page = claimRecord.answer(claimant(helen, "GET", "0001"));
        assertShows(page, "<p>Eileen Power says that this record is them.");
        assertShows(page, "<label for=\"confirm\">It is the same person"
                          + "</label>");
        browser = claimant(helen, "POST", "0001");
        String token = hidden(claimRecord.answer(browser), "token");
        // Without saying which, nothing is answered.
        page = claimRecord.answer(browser.with(fields(new String[] {
                "token", token, "prefix", "1999.2", "number", "0001" })));
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong class=\"refusal\">Please say which."
                          + "</strong>");
        browser = claimant(helen, "POST", "0001");
        done = claimRecord.answer(browser.with(fields(new String[] {
                "token", hidden(claimRecord.answer(browser), "token"),
                "prefix", "1999.2", "number", "0001",
                "answer", "confirm" })));
        assertEquals(302, done.getStatus());
        assertEquals(PERSON, done.getHeaders().get("Location"));
        // The page of the handle is now hers.
        page = person("0001");
        assertShows(page, "<h1>Eileen Power</h1>");
        assertHides(page, "The editors made this record");
        assertShows(work(null), "<a href=\"" + PERSON + "\">A. N. Other</a>");
    }

    /** IDENT-2, 6.3 */
    public void testTheLaterHandleSendsTheReaderOnToTheEarlier()
            throws Exception {
        published();
        // Eileen Power is given 1999.2/0001 for the second name,
        // which is then set aside; the first is made a record,
        // 1999.2/0002, which she claims.
        identities.claim(eileen, now(), "2");
        identified("2", "claimant", "", "");
        identified("2", "nobody", "", "");
        identified("1", "new", "", "E. E. Power");
        assertEquals(200, person("0002").getStatus());
        identities.claimRecord(eileen, identities.record("1999.2/0002"));
        identities.answerRecordClaim(helen,
                identities.record("1999.2/0002"), true);
        Response page = person("0002");
        assertEquals(302, page.getStatus());
        assertEquals(PERSON, page.getHeaders().get("Location"));
        page = person("0001");
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>Eileen Power</h1>");
        assertShows(page, "Handle: 1999.2/0001");
        assertShows(page, "The handle 1999.2/0002 leads here too.");
        assertShows(page, "<a href=\"" + WORK + "\">");
    }
}
