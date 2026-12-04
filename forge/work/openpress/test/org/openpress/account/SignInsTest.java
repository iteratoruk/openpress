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

import org.openpress.work.Scratch;

/**
 * Section numbers are those of the note doc/sign-in.txt.
 */
public class SignInsTest extends TestCase {

    private static final String ADDRESS = "A.Lovelace@example.ac.uk";

    private static final String PASSWORD = "analytical engine";

    private Scratch scratch;
    private Accounts accounts;
    private SignIns signIns;

    public SignInsTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            accounts = new Accounts(scratch.database(), 259200);
            // Five failures in a quarter of an hour.
            signIns = new SignIns(scratch.database(), 5, 900);
            open("Ada Lovelace", ADDRESS, PASSWORD);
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

    /** Registers and confirms: the account is open afterwards. */
    private Account open(String name, String address, String password)
            throws Exception {
        Registration asked = new Registration();
        asked.setName(name);
        asked.setAddress(address);
        asked.setPassword(password);
        accounts.register(asked);
        Map message = ObjectLiteral.read(scratch.found("select body from job"
                + " where sequence = (select max(sequence) from job)"));
        return accounts.confirm((String) message.get("token"));
    }

    private String attempts(String where) throws Exception {
        return scratch.found("select count(*) from op_sign_in_attempt"
                             + (where == null ? "" : " where " + where));
    }

    private void failing(int times, String address) {
        for (int i = 0; i < times; i++) {
            Attempt attempt = signIns.attempt(address, "not the password");
            assert("failure " + (i + 1) + " was accepted", !attempt.isAccepted());
            assert("failure " + (i + 1) + " was refused for now",
                   !attempt.isRefusedForNow());
        }
    }

    /** 3.1 */
    public void testTheAddressAndPasswordOfAnAccountAreAccepted() {
        Attempt attempt = signIns.attempt(ADDRESS, PASSWORD);
        assert("not accepted", attempt.isAccepted());
        assert("refused for now", !attempt.isRefusedForNow());
        assertEquals(accounts.find(ADDRESS).getAccountNo(),
                     attempt.getAccount().getAccountNo());
    }

    /** 3.1 */
    public void testTheCapitalsOfTheAddressDoNotMatter() {
        assert(signIns.attempt("a.lovelace@EXAMPLE.ac.uk", PASSWORD).isAccepted());
        assert(signIns.attempt("  " + ADDRESS + " ", PASSWORD).isAccepted());
    }

    /** 3.1, 3.2 */
    public void testAWrongPasswordIsNotAccepted() {
        Attempt attempt = signIns.attempt(ADDRESS, "Analytical Engine");
        assert(!attempt.isAccepted());
        assert(attempt.getAccount() == null);
        assert(!attempt.isRefusedForNow());
    }

    /** 3.2 */
    public void testAnAddressWithoutAnAccountIsNotAccepted() {
        Attempt attempt = signIns.attempt("nobody@example.ac.uk", PASSWORD);
        assert(!attempt.isAccepted());
        assert(!attempt.isRefusedForNow());
    }

    /** 3.1 */
    public void testAnAccountThatIsNotActiveIsNotSignedInTo() throws Exception {
        scratch.run("update op_account set state = 'closed'");
        assert(!signIns.attempt(ADDRESS, PASSWORD).isAccepted());
    }

    /** 3.2: nothing given is an error. */
    public void testNothingGivenIsNotAccepted() {
        assert(!signIns.attempt(null, null).isAccepted());
        assert(!signIns.attempt("", "").isAccepted());
        assert(!signIns.attempt(ADDRESS, null).isAccepted());
    }

    /** 3.4 */
    public void testEveryAttemptIsRecordedByItsAddress() throws Exception {
        signIns.attempt(ADDRESS, "not the password");
        signIns.attempt(ADDRESS, PASSWORD);
        signIns.attempt("Nobody@example.ac.uk", PASSWORD);
        assertEquals("3", attempts(null));
        assertEquals("1", attempts("address_key = 'a.lovelace@example.ac.uk' and accepted"));
        assertEquals("1", attempts("address_key = 'a.lovelace@example.ac.uk' and not accepted"));
        assertEquals("1", attempts("address_key = 'nobody@example.ac.uk' and not accepted"));
    }

    /** 5.1, 5.2 */
    public void testAfterFiveFailuresEvenTheRightPasswordIsRefusedForNow()
            throws Exception {
        failing(5, ADDRESS);
        Attempt attempt = signIns.attempt(ADDRESS, PASSWORD);
        assert("accepted", !attempt.isAccepted());
        assert("not refused for now", attempt.isRefusedForNow());
    }

    /** 5.2 */
    public void testAnAttemptRefusedForNowIsNotRecorded() throws Exception {
        failing(5, ADDRESS);
        signIns.attempt(ADDRESS, PASSWORD);
        signIns.attempt(ADDRESS, "not the password");
        assertEquals("5", attempts(null));
    }

    /** 5.1 */
    public void testFourFailuresLeaveTheAddressOpen() {
        failing(4, ADDRESS);
        assert(signIns.attempt(ADDRESS, PASSWORD).isAccepted());
    }

    /** 5.1 */
    public void testAnAcceptedAttemptWipesTheSlate() {
        failing(4, ADDRESS);
        assert(signIns.attempt(ADDRESS, PASSWORD).isAccepted());
        failing(4, ADDRESS);
        assert(signIns.attempt(ADDRESS, PASSWORD).isAccepted());
    }

    /** 5.1: failures are counted by address. */
    public void testTheFailuresOfOneAddressDoNotCloseAnother() throws Exception {
        open("Charles Babbage", "babbage@example.ac.uk", "difference engine");
        failing(5, ADDRESS);
        assert(signIns.attempt("babbage@example.ac.uk", "difference engine").isAccepted());
    }

    /** 5.3 */
    public void testAnAddressNobodyHoldsIsRefusedForNowInTheSameWay() {
        failing(5, "nobody@example.ac.uk");
        assert(signIns.attempt("nobody@example.ac.uk", "anything").isRefusedForNow());
        assert(signIns.attempt("NOBODY@example.ac.uk", "anything").isRefusedForNow());
    }

    /** 5.2 */
    public void testTheAddressOpensAgainWhenTheFailuresAreOld() throws Exception {
        signIns = new SignIns(scratch.database(), 2, 2);
        failing(2, ADDRESS);
        assert(signIns.attempt(ADDRESS, PASSWORD).isRefusedForNow());
        Thread.sleep(3500);
        assert(signIns.attempt(ADDRESS, PASSWORD).isAccepted());
    }
}
