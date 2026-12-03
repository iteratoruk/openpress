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
package org.openpress.account;

import java.util.Map;

import junit.framework.TestCase;

import com.iterator.commons.literal.ObjectLiteral;
import com.iterator.commons.secret.Secret;

import org.openpress.work.Scratch;

/**
 * Note ACCOUNT-1, sections 3 to 7.
 */
public class AccountsTest extends TestCase {

    /** Three days. */
    private static final int LIFETIME = 259200;

    private Scratch scratch;
    private Accounts accounts;

    public AccountsTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
        accounts = new Accounts(scratch.database(), LIFETIME);
    }

    protected void tearDown() {
        try {
            scratch.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private static Registration asking(String name, String address,
                                       String password) {
        Registration asked = new Registration();
        asked.setName(name);
        asked.setAddress(address);
        asked.setPassword(password);
        return asked;
    }

    private static Registration ada() {
        return asking("Ada Lovelace", "A.Lovelace@example.ac.uk",
                      "analytical engine");
    }

    private String count(String table) throws Exception {
        return scratch.found("select count(*) from " + table);
    }

    /** The message last put on the queue, read. */
    private Map message() throws Exception {
        return ObjectLiteral.read(scratch.found("select body from job"
                + " where sequence = (select max(sequence) from job)"));
    }

    /** Registers, and gives the token that was sent. */
    private String registered(Registration asked) throws Exception {
        accounts.register(asked);
        return (String) message().get("token");
    }

    private String objection(Registration asked, String field) {
        return (String) accounts.objections(asked).get(field);
    }

    /** 3.1 */
    public void testARegistrationInOrderMeetsNoObjection() {
        assert(accounts.objections(ada()).isEmpty());
        Registration twice = ada();
        twice.setPasswordAgain("analytical engine");
        assert(accounts.objections(twice).isEmpty());
    }

    /** 3.2 */
    public void testTheNameMustBeThereAndNotTooLong() {
        assertNotNull("none", objection(
                asking(null, "a@example.org", "analytical"), "name"));
        assertNotNull("blank", objection(
                asking("   ", "a@example.org", "analytical"), "name"));
        StringBuffer name = new StringBuffer();
        for (int i = 0; i < 200; i++) {
            name.append('a');
        }
        assert(accounts.objections(asking(name.toString(), "a@example.org",
                                          "analytical")).isEmpty());
        assertNotNull("201 characters", objection(asking(name + "a",
                "a@example.org", "analytical"), "name"));
    }

    /** 3.3 */
    public void testTheAddressMustHaveTheShapeOfOne() {
        String[] bad = {
            null, "", "ada", "ada@", "@example.org", "ada@example",
            "ada lovelace@example.org", "ada@exam ple.org",
            "ada@@example.org", "ada@example.org@example.org",
            "ada@.org", "ada@example.",
        };
        for (int i = 0; i < bad.length; i++) {
            assertNotNull(String.valueOf(bad[i]), objection(
                    asking("Ada", bad[i], "analytical"), "address"));
        }
        String[] good = {
            "ada@example.org", "A.Lovelace@Example.AC.UK",
            " ada@example.org ", "o'brien+papers@maths.ox.ac.uk",
        };
        for (int i = 0; i < good.length; i++) {
            assert(good[i], accounts.objections(
                    asking("Ada", good[i], "analytical")).isEmpty());
        }
    }

    /** 3.4; 8.1 */
    public void testThePasswordMustHaveEightCharactersAndBeTypedAlike() {
        assertNotNull("none", objection(
                asking("Ada", "a@example.org", null), "password"));
        assertNotNull("seven", objection(
                asking("Ada", "a@example.org", "1234567"), "password"));
        assert(accounts.objections(
                asking("Ada", "a@example.org", "12345678")).isEmpty());

        Registration unlike = ada();
        unlike.setPasswordAgain("analytical engin");
        assertNotNull("unlike", objection(unlike, "passwordAgain"));
        assert(objection(unlike, "password") == null);
    }

    /** 3.5 */
    public void testWhileThereIsAFaultNothingIsStoredOrSent()
            throws Exception {
        try {
            accounts.register(asking("Ada", "ada", "analytical engine"));
            fail("registered a mistaken address");
        } catch (IllegalArgumentException expected) {
        }
        assertEquals("0", count("op_registration"));
        assertEquals("0", count("job"));
    }

    /** 3.6, 6.1 */
    public void testARegistrationIsStoredAndItsMessageQueued()
            throws Exception {
        accounts.register(asking("  Ada Lovelace ",
                " A.Lovelace@example.ac.uk ", "analytical engine"));
        assertEquals("A.Lovelace@example.ac.uk|a.lovelace@example.ac.uk"
                     + "|Ada Lovelace", scratch.found("select address,"
                     + " address_key, name from op_registration"));
        assertEquals("mail|waiting|text/x-object-literal", scratch.found(
                "select queue, state, content_type from job"));
        Map message = message();
        assertEquals("registration", message.get("message"));
        assertEquals("A.Lovelace@example.ac.uk", message.get("to"));
        assertEquals("Ada Lovelace", message.get("name"));
        assertEquals(32, ((String) message.get("token")).length());
        assertEquals(4, message.size());

        // And there is nobody yet.
        assertEquals("0", count("op_person"));
        assertEquals("0", count("op_account"));
    }

    /** 9; SECRET-1, 3.1 */
    public void testTheTokenIsKeptOnlyAsItsDigest() throws Exception {
        String token = registered(ada());
        assertEquals(Secret.sha1(token), scratch.found(
                "select token_digest from op_registration"));
    }

    /** 7.1, 7.5 */
    public void testThePasswordIsKeptOnlyAsADigest() throws Exception {
        accounts.register(ada());
        String stored = scratch.found("select password from op_registration");
        assert(stored, stored.startsWith("sha1$1000$"));
        assert(Password.matches(stored, "analytical engine"));
        assert(scratch.found("select body from job")
                .indexOf("analytical") < 0);
    }

    /** 3.7 */
    public void testARegistrationIsGoodForThreeDays() throws Exception {
        accounts.register(ada());
        assertEquals("1", scratch.found("select count(*) from op_registration"
                + " where expires_at > asked_at + '71 hours'::timespan"
                + " and expires_at < asked_at + '73 hours'::timespan"));
    }

    /** 4.1, 4.4 */
    public void testConfirmingMakesThePersonAndTheirAccount()
            throws Exception {
        String token = registered(ada());
        Account account = accounts.confirm(token);
        assertNotNull("confirmed", account);
        assertEquals("A.Lovelace@example.ac.uk", account.getAddress());
        assertEquals(Account.ACTIVE, account.getState());

        assertEquals("Ada Lovelace", scratch.found("select name from op_person"
                + " where person_no = " + account.getPersonNo()));
        assertEquals(account.getAccountNo() + "|A.Lovelace@example.ac.uk"
                     + "|a.lovelace@example.ac.uk|active",
                     scratch.found("select account_no, address, address_key,"
                                   + " state from op_account"));
        assertEquals(scratch.found("select password from op_registration"),
                     scratch.found("select password from op_account"));
        assertEquals(account.getAccountNo() + "|opened|active",
                     scratch.found("select account_no, event, state"
                                   + " from op_account_event"));
        assertEquals("1", scratch.found("select count(*) from op_registration"
                                        + " where used_at is not null"));
    }

    /** 4.1: and the account can be found by its address. */
    public void testAnAccountIsFoundByItsAddressWhateverTheCapitals()
            throws Exception {
        assert(accounts.find("a.lovelace@example.ac.uk") == null);
        Account account = accounts.confirm(registered(ada()));
        Account found = accounts.find(" A.LOVELACE@example.ac.uk ");
        assertNotNull("found", found);
        assertEquals(account.getAccountNo(), found.getAccountNo());
        assert(Password.matches(found.getPassword(), "analytical engine"));
        assert(accounts.find("lovelace@example.ac.uk") == null);
        assert(accounts.find(null) == null);
    }

    /** 4.2 */
    public void testATokenConfirmsOnce() throws Exception {
        String token = registered(ada());
        assertNotNull("first", accounts.confirm(token));
        assert(accounts.confirm(token) == null);
        assertEquals("1", count("op_account"));
        assertEquals("1", count("op_person"));
    }

    /** 4.2 */
    public void testWhatIsNoTokenConfirmsNothing() throws Exception {
        registered(ada());
        assert(accounts.confirm("0123456789abcdef0123456789abcdef") == null);
        assert(accounts.confirm("") == null);
        assert(accounts.confirm(null) == null);
        assert(accounts.confirm("x' or 'a' = 'a") == null);
        assertEquals("0", count("op_account"));
    }

    /** 4.2, 3.7 */
    public void testARegistrationTooOldConfirmsNothing() throws Exception {
        String token = registered(ada());
        scratch.run("update op_registration set expires_at ="
                    + " 'now'::datetime - '1 second'::timespan");
        assert(accounts.confirm(token) == null);
        assertEquals("0", count("op_account"));
    }

    /** 3.8 */
    public void testEachRegistrationOfAnAddressKeepsItsOwnPassword()
            throws Exception {
        String hers = registered(ada());
        String another = registered(asking("Not Ada",
                "a.lovelace@EXAMPLE.ac.uk", "somebody else's"));
        assertEquals("2", count("op_registration"));

        Account account = accounts.confirm(hers);
        assert(Password.matches(account.getPassword(), "analytical engine"));
        assert(!Password.matches(account.getPassword(), "somebody else's"));
        assertEquals("Ada Lovelace", scratch.found("select name from op_person"));

        // 4.3: the other is now good for nothing.
        assert(accounts.confirm(another) == null);
        assertEquals("1", count("op_account"));
        assertEquals("1", count("op_person"));
        assertEquals("2", scratch.found("select count(*) from op_registration"
                                        + " where used_at is not null"));
    }

    /** 5.1, 5.2, 6.1 */
    public void testAnAddressThatHasAnAccountIsToldSoByMailOnly()
            throws Exception {
        accounts.confirm(registered(ada()));
        accounts.register(asking("Somebody", "a.lovelace@EXAMPLE.ac.uk",
                                 "something else"));
        assertEquals("1", count("op_registration"));
        assertEquals("2", count("job"));
        Map message = message();
        assertEquals("already-registered", message.get("message"));
        assertEquals("a.lovelace@EXAMPLE.ac.uk", message.get("to"));
        assertEquals(2, message.size());
    }
}
