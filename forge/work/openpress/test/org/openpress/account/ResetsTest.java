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
 * Forgotten passwords, against the scratch database.  The section
 * numbers are those of the note doc/forgotten.txt (ACCOUNT-3).
 */
public class ResetsTest extends TestCase {

    private static final String ADDRESS = "A.Lovelace@example.ac.uk";

    private static final String PASSWORD = "analytical engine";

    private Scratch scratch;
    private Accounts accounts;
    private Resets resets;
    private Account ada;

    public ResetsTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            accounts = new Accounts(scratch.database(), 259200);
            // A day to use a reset; three letters in a day.
            resets = new Resets(scratch.database(), 86400, 3, 86400);
            ada = open("Ada Lovelace", ADDRESS, PASSWORD);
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

    /** Registers and confirms: the account is open afterwards. */
    private Account open(String name, String address, String password)
            throws Exception {
        Registration asked = new Registration();
        asked.setName(name);
        asked.setAddress(address);
        asked.setPassword(password);
        accounts.register(asked);
        return accounts.confirm((String) lastJob().get("token"));
    }

    private int jobs() throws Exception {
        return Integer.parseInt(scratch.found("select count(*) from job"));
    }

    private String resets(String where) throws Exception {
        return scratch.found("select count(*) from op_password_reset"
                             + (where == null ? "" : " where " + where));
    }

    /** Asks, and gives the token that the letter carries. */
    private String asked() throws Exception {
        int before = jobs();
        resets.ask(ADDRESS);
        assertEquals("letters queued", before + 1, jobs());
        return (String) lastJob().get("token");
    }

    private boolean opens(String password) {
        return Password.matches(accounts.find(ADDRESS).getPassword(),
                                password);
    }

    /** 3.1 */
    public void testAskingQueuesALetterWithATokenToTheHolder()
            throws Exception {
        int before = jobs();
        resets.ask("a.lovelace@EXAMPLE.ac.uk");
        assertEquals(before + 1, jobs());
        Map letter = lastJob();
        assertEquals("password-reset", letter.get("message"));
        assertEquals(ADDRESS, letter.get("to"));
        assertEquals("Ada Lovelace", letter.get("name"));
        assertEquals(32, ((String) letter.get("token")).length());
        assertEquals("mail", scratch.found("select queue from job where"
                + " sequence = (select max(sequence) from job)"));
    }

    /** 3.1 */
    public void testOnlyTheDigestOfTheTokenIsStored() throws Exception {
        String token = asked();
        assertEquals("1", resets(null));
        assertEquals("0", resets("token_digest = '" + token + "'"));
        assertEquals("1", resets("token_digest = '" + Secret.sha1(token)
                + "' and account_no = " + ada.getAccountNo()
                + " and address_key = 'a.lovelace@example.ac.uk'"
                + " and used_at is null"));
    }

    /** 3.2 */
    public void testAnAddressWithoutAnAccountGetsNothing() throws Exception {
        int before = jobs();
        resets.ask("nobody@example.ac.uk");
        resets.ask("");
        resets.ask(null);
        resets.ask("not an address");
        assertEquals(before, jobs());
        assertEquals("0", resets(null));
    }

    /** 3.4 */
    public void testAFourthLetterInADayIsNotSent() throws Exception {
        asked();
        asked();
        asked();
        int before = jobs();
        resets.ask(ADDRESS);
        resets.ask("a.lovelace@example.ac.uk");
        assertEquals(before, jobs());
        assertEquals("3", resets(null));
    }

    /** 3.4 */
    public void testLettersOlderThanADayAreNotCounted() throws Exception {
        asked();
        asked();
        asked();
        scratch.run("update op_password_reset set asked_at ="
                    + " asked_at - '25 hours'::timespan");
        asked();
        assertEquals("4", resets(null));
    }

    /** 3.4: one holder's letters do not count against another. */
    public void testTheLimitIsEachAddressesOwn() throws Exception {
        open("Charles Babbage", "babbage@example.ac.uk", "difference no. 2");
        asked();
        asked();
        asked();
        int before = jobs();
        resets.ask("babbage@example.ac.uk");
        assertEquals(before + 1, jobs());
        assertEquals("Charles Babbage", lastJob().get("name"));
    }

    /** 3.5 */
    public void testAskingLeavesThePasswordAsItWas() throws Exception {
        asked();
        assert(opens(PASSWORD));
    }

    /** 4.1 */
    public void testATokenJustSentCanBeUsed() throws Exception {
        assert(resets.isUsable(asked()));
    }

    /** 4.4 */
    public void testWhatIsNoTokenCannotBeUsed() throws Exception {
        asked();
        assert(!resets.isUsable(null));
        assert(!resets.isUsable(""));
        assert(!resets.isUsable(Secret.next()));
        assert(resets.use(Secret.next(), "a new password") == null);
        assert(resets.use(null, "a new password") == null);
        assert(opens(PASSWORD));
    }

    /** 4.2 */
    public void testUsingItSetsThePassword() throws Exception {
        Account account = resets.use(asked(), "difference engine");
        assert("no account was returned", account != null);
        assertEquals(ada.getAccountNo(), account.getAccountNo());
        assert("the new password does not open it",
               opens("difference engine"));
        assert("the old password still opens it", !opens(PASSWORD));
    }

    /** 4.2 */
    public void testTheHistoryRecordsTheChange() throws Exception {
        resets.use(asked(), "difference engine");
        assertEquals("1", scratch.found("select count(*) from"
                + " op_account_event where account_no = "
                + ada.getAccountNo() + " and event = 'password-changed'"
                + " and state = 'active'"));
        assertEquals("active", accounts.find(ADDRESS).getState());
    }

    /** 4.1 */
    public void testATokenIsUsedOnce() throws Exception {
        String token = asked();
        resets.use(token, "difference engine");
        assert(!resets.isUsable(token));
        assert(resets.use(token, "something else") == null);
        assert(opens("difference engine"));
    }

    /** 4.1 */
    public void testATokenOlderThanADayCannotBeUsed() throws Exception {
        String token = asked();
        scratch.run("update op_password_reset set expires_at ="
                    + " expires_at - '86401 seconds'::timespan");
        assert(!resets.isUsable(token));
        assert(resets.use(token, "difference engine") == null);
        assert(opens(PASSWORD));
    }

    /** 4.1: until then it can. */
    public void testATokenNearlyADayOldCanBeUsed() throws Exception {
        String token = asked();
        scratch.run("update op_password_reset set expires_at ="
                    + " expires_at - '86000 seconds'::timespan");
        assert(resets.isUsable(token));
    }

    /** 4.3 */
    public void testTheOtherResetsOfTheAccountAreSpent() throws Exception {
        String first = asked();
        String second = asked();
        assert(resets.isUsable(first));
        resets.use(second, "difference engine");
        assert(!resets.isUsable(first));
        assert(resets.use(first, "something else") == null);
        assert(opens("difference engine"));
    }

    /** 4.3: and nobody else's. */
    public void testAnotherAccountsResetIsLeftAlone() throws Exception {
        open("Charles Babbage", "babbage@example.ac.uk", "difference no. 2");
        resets.ask("babbage@example.ac.uk");
        String his = (String) lastJob().get("token");
        resets.use(asked(), "difference engine");
        assert(resets.isUsable(his));
    }

    /** 4.2, 4.4 */
    public void testAPasswordThatWillNotDoIsRefused() throws Exception {
        String token = asked();
        assert(resets.objections("short", "short").containsKey("password"));
        assert(resets.objections("long enough", "long enuogh")
                     .containsKey("passwordAgain"));
        assert(resets.objections("long enough", "long enough").isEmpty());
        try {
            resets.use(token, "short");
            fail("a password of five characters was taken");
        } catch (IllegalArgumentException e) {
            // As it should be.
        }
        assert(opens(PASSWORD));
        assert("the reset was spent on a refusal", resets.isUsable(token));
    }
}
