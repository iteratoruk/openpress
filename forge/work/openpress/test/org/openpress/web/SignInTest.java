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
import com.iterator.web.Session;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.account.Registration;
import org.openpress.account.SignIns;
import org.openpress.journal.Journals;
import org.openpress.journal.Submissions;
import org.openpress.work.Scratch;

/**
 * Note ACCOUNT-2, sections 4 and 6: the pages of signing in and out.
 */
public class SignInTest extends TestCase {

    private static final String ADDRESS = "ada@example.ac.uk";
    private static final String PASSWORD = "analytical engine";
    private static final String WRONG =
        "That address and password do not open an account here.";
    private static final String TOO_MANY = "too many attempts";

    private Scratch scratch;
    private Accounts accounts;
    private Account ada;
    private SignIn signIn;
    private SignOut signOut;
    private ShowAccount showAccount;
    private Confirm confirm;

    public SignInTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            accounts = new Accounts(scratch.database(), 259200);
            Binder binder = new Binder(PostgresConverters.registry());
            Templates templates = new Templates(new File(
                    System.getProperty("module.directory"),
                    "web/WEB-INF/templates"), binder);
            signIn = new SignIn(new SignIns(scratch.database(), 5, 900),
                                templates);
            signOut = new SignOut();
            showAccount = new ShowAccount(accounts,
                    new Submissions(scratch.database(), null),
                    new Journals(scratch.database()),
                    new org.openpress.journal.Reviews(scratch.database(), 2592000),
                    templates);
            confirm = new Confirm(accounts, templates);
            ada = accounts.confirm(asked("Ada Lovelace", ADDRESS, PASSWORD));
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

    /** Registers, and gives the token that was sent. */
    private String asked(String name, String address, String password)
            throws Exception {
        Registration asked = new Registration();
        asked.setName(name);
        asked.setAddress(address);
        asked.setPassword(password);
        accounts.register(asked);
        return (String) ObjectLiteral.read(scratch.found(
                "select body from job where sequence ="
                + " (select max(sequence) from job)")).get("token");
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

    /**
     * A browser: what is made of this request with with() shares its
     * session.  It is a POST because with() keeps the method.
     */
    private Request browser = new Request("r1", "POST", "/", null);

    /** Sends the form the browser was last shown at /sign-in. */
    private Response sent(String address, String password) throws Exception {
        Map fields = new HashMap();
        fields.put("token", token(signIn.answer(browser)));
        if (address != null) {
            fields.put("address", address);
        }
        if (password != null) {
            fields.put("password", password);
        }
        return signIn.answer(posting(fields));
    }

    private Request posting(Map fields) {
        return browser.with(fields);
    }

    private String attempts() throws Exception {
        return scratch.found("select count(*) from op_sign_in_attempt");
    }

    /** 6.1, 6.5 */
    public void testTheFormIsShown() throws Exception {
        Response page = signIn.answer(
                new Request("r0", "GET", "/sign-in", null));
        assertEquals(200, page.getStatus());
        assertShows(page, "<form method=\"post\" action=\"/sign-in\">");
        assertShows(page, "<label for=\"address\">");
        assertShows(page, "id=\"address\"");
        assertShows(page, "<label for=\"password\">");
        assertShows(page, "type=\"password\" name=\"password\" id=\"password\"");
        assertEquals(32, token(page).length());
        assertHides(page, "class=\"refusal\"");
    }

    /** 4.1, 6.2 */
    public void testTheRightAddressAndPasswordSignIn() throws Exception {
        Session before = browser.beginSession();
        Response response = sent(ADDRESS, PASSWORD);
        assertSendsTo("/account", response);
        Session after = browser.getSession();
        assert("the session was not renewed", after != before);
        assert(before.isEnded());
        assertEquals(String.valueOf(ada.getAccountNo()), after.get("account"));
    }

    /** 6.2 */
    public void testTheAccountPageSaysWhoIsSignedIn() throws Exception {
        sent(ADDRESS, PASSWORD);
        Response page = showAccount.answer(browser);
        assertEquals(200, page.getStatus());
        assertShows(page, "Ada Lovelace");
        assertShows(page, ADDRESS);
        assertShows(page, "<form method=\"post\" action=\"/sign-out\">");
        assertEquals(32, token(page).length());
    }

    /** 3.2, 6.1 */
    public void testAWrongPasswordIsToldOnlyThatTheTwoDoNotOpenAnAccount()
            throws Exception {
        Response page = sent(ADDRESS, "difference engine");
        assertEquals(200, page.getStatus());
        assertShows(page, WRONG);
        assertShows(page, "value=\"" + ADDRESS + "\"");
        assertHides(page, "difference engine");
        assert(browser.getSession().get("account") == null);
    }

    /** 3.2 */
    public void testAnAddressWithoutAnAccountIsToldTheSame() throws Exception {
        Response page = sent("nobody@example.ac.uk", PASSWORD);
        assertEquals(200, page.getStatus());
        assertShows(page, WRONG);
        assertHides(page, TOO_MANY);
    }

    /** 5.3 */
    public void testAnAddressRefusedForNowIsToldToWait() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertShows(sent(ADDRESS, "difference engine"), WRONG);
        }
        Response page = sent(ADDRESS, PASSWORD);
        assertEquals(200, page.getStatus());
        assertShows(page, TOO_MANY);
        assertHides(page, WRONG);
        assert(browser.getSession().get("account") == null);
    }

    /** 6.1: nothing typed is not an attempt. */
    public void testAFormWithNothingInItIsNoAttempt() throws Exception {
        Response page = sent("", "");
        assertEquals(200, page.getStatus());
        assertShows(page, "class=\"refusal\"");
        assertEquals("0", attempts());
    }

    /** 6.2 */
    public void testTheAccountPageSendsAStrangerToSignIn() throws Exception {
        assertSendsTo("/sign-in", showAccount.answer(browser));
    }

    /** 4.2 */
    public void testASessionOfAnAccountNoLongerActiveIsNotSignedIn()
            throws Exception {
        sent(ADDRESS, PASSWORD);
        scratch.run("update op_account set state = 'closed'");
        assertSendsTo("/sign-in", showAccount.answer(browser));
    }

    /** 4.4, 6.3 */
    public void testSigningOutEndsTheSession() throws Exception {
        sent(ADDRESS, PASSWORD);
        Map fields = new HashMap();
        fields.put("token", token(showAccount.answer(browser)));
        assertSendsTo("/sign-in", signOut.answer(posting(fields)));
        assert(browser.getSession() == null);
        assertSendsTo("/sign-in", showAccount.answer(browser));
    }

    /** 4.4 */
    public void testNobodyIsSignedOutWithoutTheTokenOfTheirForm()
            throws Exception {
        sent(ADDRESS, PASSWORD);
        assertSendsTo("/account", signOut.answer(posting(new HashMap())));
        assertEquals(200, showAccount.answer(browser).getStatus());
    }

    /** 6.4 */
    public void testThePageOfAnAccountOpenedPointsToSigningIn()
            throws Exception {
        Map token = new HashMap();
        token.put("token", asked("Charles Babbage", "babbage@example.ac.uk",
                                 "difference engine"));
        Response page = confirm.answer(
                new Request("r3", "GET", "/confirm", token));
        assertShows(page, "<a href=\"/sign-in\">");
        assert(browser.getSession() == null);
    }
}
