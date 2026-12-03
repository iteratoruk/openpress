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
import org.openpress.account.Password;
import org.openpress.work.Scratch;

/**
 * Note ACCOUNT-1, section 8 (and 5.1): the pages of registration.
 */
public class RegisterTest extends TestCase {

    private Scratch scratch;
    private Accounts accounts;
    private Register register;
    private Confirm confirm;
    private ShowPage sent;

    public RegisterTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
        accounts = new Accounts(scratch.database(), 259200);
        Binder binder = new Binder(PostgresConverters.registry());
        Templates templates = new Templates(new File(
                System.getProperty("module.directory"),
                "web/WEB-INF/templates"), binder);
        register = new Register(accounts, templates, binder);
        confirm = new Confirm(accounts, templates);
        sent = new ShowPage(templates, "account/sent.html");
    }

    protected void tearDown() {
        try {
            scratch.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private void assertShows(Response response, String text) {
        assert("no \"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) >= 0);
    }

    private void assertHides(Response response, String text) {
        assert("\"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) < 0);
    }

    /** The token in the hidden field of a page that shows the form. */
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
     * A browser that has been shown the form: what it sends next
     * comes with the form's token and in the same session.
     */
    private Request shown() throws Exception {
        Request first = new Request("r1", "POST", "/register", null);
        Map token = new HashMap();
        token.put("token", token(register.answer(first)));
        return first.with(token);
    }

    private static Map fields(String name, String address, String password,
                              String again) {
        Map fields = new HashMap();
        fields.put("name", name);
        fields.put("address", address);
        fields.put("password", password);
        fields.put("passwordAgain", again);
        return fields;
    }

    private static Map ada() {
        return fields("Ada Lovelace", "ada@example.ac.uk",
                      "analytical engine", "analytical engine");
    }

    private String count(String table) throws Exception {
        return scratch.found("select count(*) from " + table);
    }

    private String tokenSent() throws Exception {
        return (String) ObjectLiteral.read(scratch.found(
                "select body from job where sequence ="
                + " (select max(sequence) from job)")).get("token");
    }

    /** 8.1 */
    public void testTheFormIsShown() throws Exception {
        Response page = register.answer(
                new Request("r1", "GET", "/register", null));
        assertEquals(200, page.getStatus());
        assertEquals("text/html", page.getContentType());
        assertShows(page, "<form method=\"post\" action=\"/register\">");
        assertShows(page, "name=\"name\"");
        assertShows(page, "name=\"address\"");
        assertShows(page, "type=\"password\" name=\"password\"");
        assertShows(page, "type=\"password\" name=\"passwordAgain\"");
        assertEquals(32, token(page).length());
        assertHides(page, "class=\"refusal\"");
    }

    /** 8.2; 3.6 */
    public void testAFormInOrderIsStoredAndTheBrowserSentOn()
            throws Exception {
        Response response = register.answer(shown().with(ada()));
        assertEquals(302, response.getStatus());
        assertEquals("/register/sent", response.getHeaders().get("Location"));
        assertEquals("ada@example.ac.uk|Ada Lovelace", scratch.found(
                "select address, name from op_registration"));
        assertEquals("1", count("job"));
    }

    /** 3.4, 7.1: the password is taken as it was typed. */
    public void testThePasswordIsTakenAsItWasTyped() throws Exception {
        register.answer(shown().with(fields("Ada Lovelace",
                "ada@example.ac.uk", "  spaces matter  ",
                "  spaces matter  ")));
        String stored = scratch.found("select password from op_registration");
        assert(Password.matches(stored, "  spaces matter  "));
        assert(!Password.matches(stored, "spaces matter"));
    }

    /** 8.1; 3.5 */
    public void testAFormWithFaultsIsShownAgainWithoutItsPasswords()
            throws Exception {
        Response page = register.answer(shown().with(fields(
                "Ada <Lovelace>", "ada at example", "secret7", "secret7")));
        assertEquals(200, page.getStatus());
        assertShows(page, "value=\"Ada &lt;Lovelace&gt;\"");
        assertShows(page, "value=\"ada at example\"");
        assertShows(page, "That is not a mail address");
        assertShows(page, "A password needs at least 8 characters.");
        assertHides(page, "secret7");
        assertEquals("0", count("op_registration"));
        assertEquals("0", count("job"));
    }

    /** 8.1 */
    public void testTheTwoPasswordsMustBeTheSame() throws Exception {
        Response page = register.answer(shown().with(fields("Ada Lovelace",
                "ada@example.ac.uk", "analytical engine",
                "analytical engin")));
        assertEquals(200, page.getStatus());
        assertShows(page, "The two passwords are not the same.");
        assertEquals("0", count("op_registration"));

        page = register.answer(shown().with(fields("Ada Lovelace",
                "ada@example.ac.uk", "analytical engine", "")));
        assertShows(page, "The two passwords are not the same.");
        assertEquals("0", count("op_registration"));
    }

    /** 8.1: an empty form says what is needed of each field. */
    public void testAnEmptyFormIsRefusedFieldByField() throws Exception {
        Response page = register.answer(shown().with(fields("", "", "", "")));
        assertEquals(200, page.getStatus());
        assertShows(page, "Please give the name");
        assertShows(page, "Please give your mail address.");
        assertShows(page, "A password needs at least");
    }

    /** WEB-2, 6.3 */
    public void testTheSameFormSentTwiceRegistersOnce() throws Exception {
        Request sending = shown().with(ada());
        assertEquals(302, register.answer(sending).getStatus());
        Response again = register.answer(sending);
        assertEquals(200, again.getStatus());
        assertShows(again, "has been sent already");
        assertEquals("1", count("op_registration"));
    }

    /** 5.1 */
    public void testAnAddressWithAnAccountGetsTheSameAnswer()
            throws Exception {
        register.answer(shown().with(ada()));
        accounts.confirm(tokenSent());
        Response response = register.answer(shown().with(fields("Somebody",
                "ADA@example.ac.uk", "something else", "something else")));
        assertEquals(302, response.getStatus());
        assertEquals("/register/sent", response.getHeaders().get("Location"));
        assertEquals("1", count("op_registration"));
    }

    /** 8.2 */
    public void testThePageThatSaysAMessageWasSent() throws Exception {
        Response page = sent.answer(
                new Request("r1", "GET", "/register/sent", null));
        assertEquals(200, page.getStatus());
        assertShows(page, "We have sent a message");
        assertHides(page, "name=\"token\"");
    }

    private Response confirming(String token) throws Exception {
        Map named = new HashMap();
        named.put("token", token);
        return confirm.answer(
                new Request("r1", "GET", "/confirm/" + token, named));
    }

    /** 8.3, 8.4 */
    public void testFollowingTheLinkOpensTheAccount() throws Exception {
        register.answer(shown().with(ada()));
        Response page = confirming(tokenSent());
        assertEquals(200, page.getStatus());
        assertShows(page, "Your account is open");
        assertShows(page, "ada@example.ac.uk");
        assertNotNull("account", accounts.find("ada@example.ac.uk"));
    }

    /** 8.4; 4.2 */
    public void testALinkThatCannotBeUsed() throws Exception {
        register.answer(shown().with(ada()));
        String token = tokenSent();
        confirming(token);
        Response again = confirming(token);
        assertEquals(404, again.getStatus());
        assertShows(again, "This link cannot be used");
        assertShows(again, "href=\"/register\"");

        Response unknown = confirming("0123456789abcdef0123456789abcdef");
        assertEquals(404, unknown.getStatus());
        assertEquals(again.getText(), unknown.getText());
    }
}
