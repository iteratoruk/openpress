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
package org.openpress.account;

import junit.framework.TestCase;

import org.openpress.work.Scratch;

/** What is not kept for ever (note doc/housekeeping.txt, HOUSE-1, 2). */
public class HousekeepingTest extends TestCase {

    private Scratch scratch;

    public HousekeepingTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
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

    private static String ago(int days) {
        return "'now'::datetime - '" + days + " days'::timespan";
    }

    /** A registration whose time ran out so long ago. */
    private void registration(String name, int ranOut, boolean used)
            throws Exception {
        scratch.run("insert into op_registration (registration_no, address,"
                + " address_key, name, password, token_digest, asked_at,"
                + " expires_at, used_at) values ("
                + "nextval('op_registration_number'), 'a@example.org',"
                + " 'a@example.org', '" + name + "', 'digest', '" + name
                + "', " + ago(ranOut + 3) + ", " + ago(ranOut) + ", "
                + (used ? ago(ranOut + 2) : "null") + ")");
    }

    private void attempt(String address, int days, boolean accepted)
            throws Exception {
        scratch.run("insert into op_sign_in_attempt (attempt_no,"
                + " address_key, accepted, happened_at) values ("
                + "nextval('op_sign_in_number'), '" + address + "', '"
                + (accepted ? "t" : "f") + "', " + ago(days) + ")");
    }

    /** An asking for a new password whose link ran out so long ago. */
    private void reset(String token, int ranOut, boolean used)
            throws Exception {
        scratch.run("insert into op_password_reset (reset_no, account_no,"
                + " address_key, token_digest, asked_at, expires_at, used_at)"
                + " values (nextval('op_password_reset_number'), 1,"
                + " 'a@example.org', '" + token + "', " + ago(ranOut + 1)
                + ", " + ago(ranOut) + ", "
                + (used ? ago(ranOut + 1) : "null") + ")");
    }

    private String found(String column, String table, String order)
            throws Exception {
        return scratch.found("select " + column + " from " + table
                             + " order by " + order);
    }

    /** 2.2 */
    public void testRegistrationsNeverConfirmedAreRemovedInTime()
            throws Exception {
        registration("never, long ago", 31, false);
        registration("never, lately", 29, false);
        registration("confirmed long ago", 400, true);
        new Housekeeping(scratch.database(), 30).sweep();
        assertEquals("never, lately\nconfirmed long ago",
                     found("name", "op_registration", "registration_no"));
    }

    /** 2.3 */
    public void testAttemptsToSignInAreRemovedInTime() throws Exception {
        attempt("refused-long-ago@example.org", 31, false);
        attempt("accepted-long-ago@example.org", 31, true);
        attempt("refused-lately@example.org", 29, false);
        attempt("accepted-today@example.org", 0, true);
        new Housekeeping(scratch.database(), 30).sweep();
        assertEquals("refused-lately@example.org\n"
                     + "accepted-today@example.org",
                     found("address_key", "op_sign_in_attempt",
                           "attempt_no"));
    }

    /** 2.4 */
    public void testAskingsForAPasswordAreRemovedInTime() throws Exception {
        reset("unused long ago", 31, false);
        reset("used long ago", 31, true);
        reset("unused lately", 29, false);
        reset("used lately", 29, true);
        new Housekeeping(scratch.database(), 30).sweep();
        assertEquals("unused lately\nused lately",
                     found("token_digest", "op_password_reset", "reset_no"));
    }

    /** 2.5 */
    public void testNothingThatCouldStillBeUsedIsRemoved() throws Exception {
        // Each runs out tomorrow.
        registration("to confirm", -1, false);
        reset("to use", -1, false);
        new Housekeeping(scratch.database(), 0).sweep();
        assertEquals("to confirm",
                     found("name", "op_registration", "registration_no"));
        assertEquals("to use",
                     found("token_digest", "op_password_reset", "reset_no"));
    }
}
