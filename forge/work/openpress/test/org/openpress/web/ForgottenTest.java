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
import com.iterator.commons.literal.ObjectLiteral;
import com.iterator.sql.PostgresConverters;
import com.iterator.template.Templates;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Accounts;
import org.openpress.account.Registration;
import org.openpress.account.Resets;
import org.openpress.account.SignIns;
import org.openpress.journal.Journals;
import org.openpress.journal.Submissions;
import org.openpress.work.Scratch;

/**
 * The pages of a forgotten password.  The section numbers are those
 * of the note doc/forgotten.txt (ACCOUNT-3).
 */
public class ForgottenTest extends TestCase {

    private static final String ADDRESS = "ada@example.ac.uk";
    private static final String PASSWORD = "analytical engine";

    private Scratch scratch;
    private Accounts accounts;
    private Resets resets;
    private Forgotten forgotten;
    private Reset reset;
    private SignIn signIn;
    private ShowAccount showAccount;

    /**
     * A browser: what is made of this request with with() shares its
     * session.  It is a POST because with() keeps the method.
     */
    private Request browser = new Request("r1", "POST", "/", null);

    public ForgottenTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            accounts = new Accounts(scratch.database(), 259200);
            resets = new Resets(scratch.database(), 86400, 3, 86400);
            Binder binder = new Binder(PostgresConverters.registry());
            Templates templates = new Templates(new File(
                    System.getProperty("module.directory"),
                    "web/WEB-INF/templates"), binder);
            forgotten = new Forgotten(resets, templates);
            reset = new Reset(resets, templates);
            signIn = new SignIn(new SignIns(scratch.database(), 5, 900),
                                templates);
            showAccount = new ShowAccount(accounts,
                    new Submissions(scratch.database(), null),
                    new Journals(scratch.database()),
                    new org.openpress.journal.Reviews(scratch.database(), 2592000),
                    templates);
            Registration asked = new Registration();
            asked.setName("Ada Lovelace");
            asked.setAddress(ADDRESS);
            asked.setPassword(PASSWORD);
            accounts.register(asked);
            accounts.confirm((String) lastJob().get("token"));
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

    private Map lastJob() throws Exception {
        return ObjectLiteral.read(scratch.found("select body from job"
                + " where sequence = (select max(sequence) from job)"));
    }

    private int jobs() throws Exception {
        return Integer.parseInt(scratch.found("select count(*) from job"));
    }

    private void assertShows(Response response, String text) {
        assert("no \"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) >= 0);
    }

    private void assertHides(Response response, String text) {
        assert("\"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) < 0);
    }

    private void assertSendsTo(String address, Response response) {
        assertEquals(302, response.getStatus());
        assertEquals(address, response.getHeaders().get("Location"));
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

    private static Map fields(String[] pairs) {
        Map fields = new HashMap();
        for (int i = 0; i < pairs.length; i += 2) {
            fields.put(pairs[i], pairs[i + 1]);
        }
        return fields;
    }

    /** Sends the form the browser was last shown at /forgotten. */
    private Response asking(String address) throws Exception {
        return forgotten.answer(browser.with(fields(new String[] {
            "token", token(forgotten.answer(browser)),
            "address", address })));
    }

    /** Asks for Ada, and gives the token her letter carries. */
    private String sentToAda() throws Exception {
        resets.ask(ADDRESS);
        return (String) lastJob().get("token");
    }

    private Response shown(String link) throws Exception {
        return reset.answer(new Request("r2", "GET", "/reset/" + link,
                fields(new String[] { "reset", link })));
    }

    /** Sends the form the browser was last shown at /reset/LINK. */
    private Response setting(String link, String password, String again)
            throws Exception {
        Response form = reset.answer(browser.with(
                fields(new String[] { "reset", link })));
        return reset.answer(browser.with(fields(new String[] {
            "reset", link, "token", token(form),
            "password", password, "passwordAgain", again })));
    }

    /** Signs in with a browser of its own; gives that browser. */
    private Request signedIn(String password) throws Exception {
        Request other = new Request("r3", "POST", "/", null);
        signIn.answer(other.with(fields(new String[] {
            "token", token(signIn.answer(other)),
            "address", ADDRESS, "password", password })));
        return other;
    }

    /** 5.1 */
    public void testTheFormAsksForAnAddress() throws Exception {
        Response page = forgotten.answer(
                new Request("r2", "GET", "/forgotten", null));
        assertEquals(200, page.getStatus());
        assertShows(page, "<form method=\"post\" action=\"/forgotten\">");
        assertShows(page, "<label for=\"address\">");
        assertHides(page, "class=\"refusal\"");
    }

    /** 5.1 */
    public void testAnAddressWithAnAccountIsSentItsLetter() throws Exception {
        int before = jobs();
        assertSendsTo("/forgotten/sent", asking("Ada@Example.ac.uk"));
        assertEquals(before + 1, jobs());
        assertEquals("password-reset", lastJob().get("message"));
    }

    /** 3.3 */
    public void testAnAddressWithoutAnAccountIsAnsweredTheSame()
            throws Exception {
        int before = jobs();
        assertSendsTo("/forgotten/sent", asking("nobody@example.ac.uk"));
        assertEquals(before, jobs());
    }

    /** 5.1 */
    public void testNoAddressIsAskedForAgain() throws Exception {
        int before = jobs();
        Response page = asking("  ");
        assertEquals(200, page.getStatus());
        assertShows(page, "class=\"refusal\"");
        assertEquals(before, jobs());
    }

    /** WEB-2: a form that is not this browser's own does nothing. */
    public void testAFormWithoutItsTokenSendsNothing() throws Exception {
        int before = jobs();
        Response page = forgotten.answer(browser.with(
                fields(new String[] { "address", ADDRESS })));
        assertEquals(200, page.getStatus());
        assertEquals(before, jobs());
    }

    /** 5.2 */
    public void testTheLinkShowsAFormForTheNewPassword() throws Exception {
        String link = sentToAda();
        Response page = shown(link);
        assertEquals(200, page.getStatus());
        assertShows(page, "<form method=\"post\" action=\"/reset/" + link
                          + "\">");
        assertShows(page, "<label for=\"password\">");
        assertShows(page, "<label for=\"passwordAgain\">");
    }

    /** 5.2 */
    public void testALinkThatCannotBeUsedSaysSo() throws Exception {
        Response page = shown("0123456789abcdef0123456789abcdef");
        assertEquals(404, page.getStatus());
        assertShows(page, "<a href=\"/forgotten\">");
        assertHides(page, "<form");
    }

    /** 5.3 */
    public void testAPasswordThatWillDoIsSet() throws Exception {
        String link = sentToAda();
        assertSendsTo("/reset/done",
                      setting(link, "difference engine", "difference engine"));
        assertEquals(200, showAccount.answer(
                signedIn("difference engine")).getStatus());
        assertEquals(302, showAccount.answer(
                signedIn(PASSWORD)).getStatus());
    }

    /** 5.3 */
    public void testAPasswordThatWillNotDoIsAskedForAgain() throws Exception {
        String link = sentToAda();
        Response page = setting(link, "short", "short");
        assertEquals(200, page.getStatus());
        assertShows(page, "A password needs at least 8 characters.");
        assertHides(page, "value=\"short\"");
        assert(resets.isUsable(link));
        assertEquals(200, showAccount.answer(signedIn(PASSWORD)).getStatus());
    }

    /** 5.3 */
    public void testTwoTypingsThatDifferAreAskedForAgain() throws Exception {
        String link = sentToAda();
        Response page = setting(link, "difference engine",
                                "difference engime");
        assertEquals(200, page.getStatus());
        assertShows(page, "The two passwords are not the same.");
        assert(resets.isUsable(link));
    }

    /** 4.1, 5.2 */
    public void testALinkWorksOnce() throws Exception {
        String link = sentToAda();
        setting(link, "difference engine", "difference engine");
        assertEquals(404, shown(link).getStatus());
        Response again = reset.answer(browser.with(fields(new String[] {
            "reset", link, "password", "something else",
            "passwordAgain", "something else" })));
        assertEquals(404, again.getStatus());
        assertEquals(200, showAccount.answer(
                signedIn("difference engine")).getStatus());
    }

    /** WEB-2 */
    public void testAFormWithoutItsTokenSetsNothing() throws Exception {
        String link = sentToAda();
        Response page = reset.answer(browser.with(fields(new String[] {
            "reset", link, "password", "difference engine",
            "passwordAgain", "difference engine" })));
        assertEquals(200, page.getStatus());
        assert(resets.isUsable(link));
    }

    /** 4.5 */
    public void testWhoeverWasSignedInIsSoNoLonger() throws Exception {
        Request intruder = signedIn(PASSWORD);
        assertEquals(200, showAccount.answer(intruder).getStatus());
        setting(sentToAda(), "difference engine", "difference engine");
        assertSendsTo("/sign-in", showAccount.answer(intruder));
    }

    /** 3.5 */
    public void testAskingPutsNobodyOut() throws Exception {
        Request holder = signedIn(PASSWORD);
        asking(ADDRESS);
        assertEquals(200, showAccount.answer(holder).getStatus());
    }

    /** 4.6 */
    public void testSettingAPasswordSignsNobodyIn() throws Exception {
        setting(sentToAda(), "difference engine", "difference engine");
        assertSendsTo("/sign-in", showAccount.answer(browser));
    }

    /** 5.4 */
    public void testSigningInLeadsHere() throws Exception {
        assertShows(signIn.answer(new Request("r2", "GET", "/sign-in", null)),
                    "<a href=\"/forgotten\">");
    }
}
