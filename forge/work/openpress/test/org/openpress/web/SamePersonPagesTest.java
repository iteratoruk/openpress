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

import com.iterator.bind.Binder;
import com.iterator.sql.PostgresConverters;
import com.iterator.template.Templates;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.identity.Identities;
import org.openpress.identity.IdentityCase;
import org.openpress.journal.JournalsTest;

/**
 * The pages on which records are stated to be one person and to be
 * two (note doc/identity-3.txt, IDENT-3, 5 and 8).
 */
public class SamePersonPagesTest extends IdentityCase {

    private static final String PERSON = "/people/1999.2/0001";

    private SamePerson samePerson;
    private ClaimRecord claimRecord;
    private ShowPerson showPerson;
    private IdentifyAuthors identifyAuthors;

    public SamePersonPagesTest(String name) {
        super(name);
    }

    protected void setUp() {
        super.setUp();
        Templates templates = new Templates(new File(
                System.getProperty("module.directory"),
                "web/WEB-INF/templates"),
                new Binder(PostgresConverters.registry()));
        samePerson = new SamePerson(identities, accounts, templates);
        claimRecord = new ClaimRecord(identities, accounts, templates);
        showPerson = new ShowPerson(identities, templates);
        identifyAuthors = new IdentifyAuthors(works, submissions,
                identities, accounts, templates);
    }

    /**
     * Both papers published, and Helen Cam makes a record of the
     * second author of each: Alan N. Other, 1999.2/0001, of his,
     * and A. N. Other, 1999.2/0002, of hers.
     */
    private void twoRecords() throws Exception {
        published(his, miles);
        published(hers, eileen);
        identities.identify(helen, now(his), "2", Identities.NEW, null,
                            "Alan N. Other");
        identities.identify(helen, now(hers), "2", Identities.NEW, null,
                            "A. N. Other");
    }

    private static Map fields(String[] pairs) {
        Map fields = new HashMap();
        for (int i = 0; i < pairs.length; i += 2) {
            fields.put(pairs[i], pairs[i + 1]);
        }
        return fields;
    }

    /** A request for a page of the record of a handle. */
    private static Request at(Account by, String method, String number,
                              String page) {
        Request browser = new Request("r", method, "/people/1999.2/"
                + number + (page == null ? "" : "/" + page), null);
        if (by != null) {
            SignedIn.signIn(browser.beginSession(), by);
        }
        return browser.with(fields(new String[] {
                "prefix", "1999.2", "number", number }));
    }

    private static String hidden(Response page, String name) {
        String mark = "name=\"" + name + "\" value=\"";
        int at = page.getText().indexOf(mark);
        return page.getText().substring(at + mark.length(),
                page.getText().indexOf('"', at + mark.length()));
    }

    /** A form of a page sent with the token of the page. */
    private Response sent(com.iterator.web.Action page, Account by,
                          String which, String[] pairs) throws Exception {
        Request browser = at(by, "POST", "0001", which);
        Map sent = fields(pairs);
        sent.put("token", hidden(page.answer(browser), "token"));
        sent.put("prefix", "1999.2");
        sent.put("number", "0001");
        return page.answer(browser.with(sent));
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
    }

    /** 4, 7, 8.1, 8.2, 8.4 */
    public void testAnEditorJoinsTwoRecordsAndPartsThem() throws Exception {
        twoRecords();
        // Whoever is not signed in is sent to sign in and back; it
        // is no page for anybody else, nor of a handle never given.
        Response page = samePerson.answer(at(null, "GET", "0001", "same"));
        assertEquals(302, page.getStatus());
        assertEquals("/sign-in", page.getHeaders().get("Location"));
        assertNotFound(samePerson.answer(at(eileen, "GET", "0001", "same")));
        assertNotFound(samePerson.answer(at(helen, "GET", "0042", "same")));
        page = samePerson.answer(at(helen, "GET", "0001", "same"));
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>Records of Alan N. Other</h1>");
        assertShows(page, "<form method=\"post\" action=\"" + PERSON
                          + "/same\">");
        assertShows(page, "<label for=\"handle\">The handle of the other"
                          + " record</label>");
        assertShows(page, "<input type=\"submit\" value=\"They are one"
                          + " person\">");
        assertHides(page, "They are two people");
        // A handle that will not do is refused and kept.
        page = sent(samePerson, helen, "same", new String[] {
                "handle", "1999.2/0042" });
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong class=\"refusal\">No person here has"
                          + " that handle.</strong>");
        assertShows(page, "value=\"1999.2/0042\"");
        page = sent(samePerson, helen, "same", new String[] {
                "handle", "1999.2/0002" });
        assertEquals(302, page.getStatus());
        assertEquals(PERSON + "/same", page.getHeaders().get("Location"));
        assertEquals(1, rows("op_sameness"));
        // The statement is shown, with the means to take it back.
        page = samePerson.answer(at(helen, "GET", "0001", "same"));
        assertShows(page, "(1999.2/0002)");
        assertShows(page, "are stated to be one person");
        assertShows(page, "by Helen Cam, an editor");
        assertShows(page, "<input type=\"hidden\" name=\"statement\""
                          + " value=\"1\">");
        assertShows(page, "<input type=\"submit\" value=\"They are two"
                          + " people\">");
        // The page of the person has the other name and handle.
        page = showPerson.answer(at(null, "GET", "0001", null));
        assertShows(page, "<h1>Alan N. Other</h1>");
        assertShows(page, "<p>Also recorded as A. N. Other.</p>");
        assertShows(page, "The handle 1999.2/0002 leads here too.");
        page = sent(samePerson, helen, "same", new String[] {
                "statement", "1" });
        assertEquals(302, page.getStatus());
        assertEquals(PERSON, page.getHeaders().get("Location"));
        assertEquals(1, rows("op_difference"));
        assertHides(showPerson.answer(at(null, "GET", "0001", null)),
                    "Also recorded as");
        // Not a second time.
        page = sent(samePerson, helen, "same", new String[] {
                "statement", "1" });
        assertEquals(200, page.getStatus());
        assertShows(page, "<strong class=\"refusal\">That has been taken"
                          + " back already, or is not yours to take back."
                          + "</strong>");
        assertEquals(1, rows("op_difference"));
    }

    /** 5.2, 5.3, 5.5, 8.2, 8.4 */
    public void testTheHolderOfTwoAccountsAnswersForTheirRecord()
            throws Exception {
        Account second = JournalsTest.open(scratch, accounts, "E. E. Power",
                                           "eep@example.org");
        published(hers, eileen);
        identities.identify(helen, now(hers), "1", Identities.SUBMITTER,
                            null, null);
        // Her page says where the holder of another account says so.
        Response page = showPerson.answer(at(null, "GET", "0001", null));
        assertShows(page, "you hold another account");
        assertShows(page, "<a href=\"" + PERSON + "/claim\">");
        page = claimRecord.answer(at(second, "GET", "0001", "claim"));
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>Is Eileen Power you?</h1>");
        assertShows(page, "The holder of that account is written to");
        assertHides(page, "The editors made it");
        page = sent(claimRecord, second, "claim", new String[0]);
        assertEquals(302, page.getStatus());
        assertEquals(1, rows("op_record_claim"));
        assertShows(claimRecord.answer(at(second, "GET", "0001", "claim")),
                    "<p>You have said so already; its holder has yet to"
                    + " answer.</p>");
        // An editor is not asked.
        assertHides(claimRecord.answer(at(helen, "GET", "0001", "claim")),
                    "<label for=\"confirm\">");
        // The holder is, and is told that both names will be shown.
        page = claimRecord.answer(at(eileen, "GET", "0001", "claim"));
        assertShows(page, "<p>E. E. Power says that this record, which is"
                          + " yours,");
        assertShows(page, "Both names are then shown on one page");
        assertShows(page, "<label for=\"confirm\">It is the same person"
                          + "</label>");
        page = sent(claimRecord, eileen, "claim", new String[] {
                "answer", "confirm" });
        assertEquals(302, page.getStatus());
        assertEquals(PERSON, page.getHeaders().get("Location"));
        page = showPerson.answer(at(null, "GET", "0001", null));
        assertShows(page, "<h1>Eileen Power</h1>");
        assertShows(page, "<p>Also recorded as E. E. Power.</p>");
        // Either holder is shown the statement and may take it back;
        // neither is offered another record to join.
        page = samePerson.answer(at(second, "GET", "0001", "same"));
        assertEquals(200, page.getStatus());
        assertShows(page, "by the holder of both accounts");
        assertShows(page, "<input type=\"submit\" value=\"They are two"
                          + " people\">");
        assertHides(page, "name=\"handle\"");
    }

    /** 8.3 */
    public void testWhereTheEditorsIdentifyLeadsToTheRecords()
            throws Exception {
        twoRecords();
        Request browser = new Request("r", "GET",
                                      "/works/1999.1/0001/authors", null);
        SignedIn.signIn(browser.beginSession(), helen);
        Response page = identifyAuthors.answer(browser.with(fields(
                new String[] { "prefix", "1999.1", "number", "0001" })));
        assertEquals(200, page.getStatus());
        assertShows(page, "<a href=\"" + PERSON + "/same\">");
    }
}
