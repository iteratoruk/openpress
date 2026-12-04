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

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.StatementFile;

import org.openpress.Tables;

/**
 * Signing in: the trying of an address and a password, and the
 * record of every attempt (note ACCOUNT-2, sections 3 and 5).
 *
 * <pre>
 *     Attempt attempt = signIns.attempt(address, password);
 *     if (attempt.isAccepted()) {
 *         ... attempt.getAccount() is signed in ...
 *     } else if (attempt.isRefusedForNow()) {
 *         ... too many attempts for this address ...
 *     } else {
 *         ... the address and password open no account ...
 *     }
 * </pre>
 */
public class SignIns {

    private static final int LONGEST_ADDRESS = 200;

    private Database database;
    private int failuresAllowed;
    private String counted;

    /**
     * @param failuresAllowed  how many attempts at one address may
     *        fail, with none accepted, before it is refused for now
     * @param secondsCounted   for how long a failure is counted
     */
    public SignIns(Database database, int failuresAllowed,
                   int secondsCounted) {
        this.database = database;
        this.failuresAllowed = failuresAllowed;
        this.counted = secondsCounted + " seconds";
    }

    /** The statements used here, for the mapper of the database. */
    public static StatementFile statements() {
        return Tables.file(SignIns.class, "sign-in.sql");
    }

    /**
     * Tries an address and a password, and records the attempt
     * unless the address is refused for now.  Nothing that is given
     * is a mistake: what opens no account is not accepted.
     */
    public Attempt attempt(String address, final String password) {
        String key = address == null ? "" : address.trim().toLowerCase();
        if (key.length() == 0) {
            return new Attempt(null, false);
        }
        if (key.length() > LONGEST_ADDRESS) {
            key = key.substring(0, LONGEST_ADDRESS);
        }
        final StoredAttempt attempt = new StoredAttempt();
        attempt.setAddressKey(key);
        attempt.setCounted(counted);
        return (Attempt) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                if (failures(session, attempt) >= failuresAllowed) {
                    return new Attempt(null, true);
                }
                Account asked = new Account();
                asked.setAddressKey(attempt.getAddressKey());
                Account account = (Account) session.queryOne(
                        "account.byAddress", asked, Account.class);
                // A password is tried whether there is an account
                // or not, so that the answer takes as long (3.3).
                boolean opens = account == null
                        ? Password.matchesNone(password)
                        : Password.matches(account.getPassword(), password)
                          && Account.ACTIVE.equals(account.getState());
                attempt.setAccepted(opens);
                session.update("signIn.insert", attempt);
                return new Attempt(opens ? account : null, false);
            }
        });
    }

    /**
     * How many attempts at the address have failed of late, with
     * none accepted since.
     */
    private static int failures(DatabaseSession session,
                                StoredAttempt attempt) {
        StoredAttempt last = (StoredAttempt) session.queryOne(
                "signIn.lastAccepted", attempt, StoredAttempt.class);
        attempt.setAttemptNo(last == null || last.getAttemptNo() == null
                             ? new Integer(0) : last.getAttemptNo());
        StoredAttempt found = (StoredAttempt) session.queryOne(
                "signIn.failuresSince", attempt, StoredAttempt.class);
        return found.getFailures();
    }
}
