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

import java.util.HashMap;
import java.util.Map;

import com.iterator.commons.secret.Secret;
import com.iterator.queue.Job;
import com.iterator.queue.JobQueue;
import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.StatementFile;
import com.iterator.sql.Work;

import org.openpress.Tables;

/**
 * Forgotten passwords (note doc/forgotten.txt, ACCOUNT-3): the
 * asking for a password to be set anew, and the setting of it by
 * whoever was sent the token.
 *
 * <pre>
 *     resets.ask("a.lovelace@example.ac.uk");    // a letter, perhaps
 *     ...
 *     if (resets.isUsable(token)
 *             &amp;&amp; resets.objections(password, again).isEmpty()) {
 *         resets.use(token, password);
 *     }
 * </pre>
 */
public class Resets {

    private Database database;
    private String lifetime;
    private int lettersAllowed;
    private String counted;
    private JobQueue mail = new JobQueue("mail");

    /**
     * @param secondsToUse    how long a reset is good for
     * @param lettersAllowed  how many letters one address may be
     *        sent
     * @param secondsCounted  within this long
     */
    public Resets(Database database, int secondsToUse, int lettersAllowed,
                  int secondsCounted) {
        this.database = database;
        this.lifetime = secondsToUse + " seconds";
        this.lettersAllowed = lettersAllowed;
        this.counted = secondsCounted + " seconds";
    }

    /** The statements used here, for the mapper of the database. */
    public static StatementFile statements() {
        return Tables.file(Resets.class, "reset.sql");
    }

    /**
     * Stores a reset for the account of the address and queues the
     * letter that carries its token; or does nothing, if the
     * address has no active account or has been sent its letters
     * for now.  Whoever calls cannot tell which.
     */
    public void ask(String address) {
        final StoredReset reset = new StoredReset();
        reset.setAddressKey(Accounts.key(address));
        reset.setLifetime(lifetime);
        reset.setCounted(counted);
        if (reset.getAddressKey().length() == 0) {
            return;
        }
        final String token = Secret.next();
        reset.setTokenDigest(Secret.sha1(token));
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                Account account = Accounts.byAddress(session,
                                                     reset.getAddressKey());
                if (account == null
                        || !Account.ACTIVE.equals(account.getState())) {
                    return null;
                }
                StoredReset sent = (StoredReset) session.queryOne(
                        "reset.lettersSince", reset, StoredReset.class);
                if (sent.getLetters() >= lettersAllowed) {
                    return null;
                }
                reset.setAccountNo(account.getAccountNo());
                session.update("reset.insert", reset);

                Person asked = new Person();
                asked.setPersonNo(account.getPersonNo());
                Person person = (Person) session.queryOne("person.byNumber",
                        asked, Person.class);
                Map message = new HashMap();
                message.put("message", "password-reset");
                message.put("to", account.getAddress());
                message.put("name", person.getName());
                message.put("token", token);
                Job job = new Job();
                job.writeBody(message);
                mail.put(session, job);
                return null;
            }
        });
    }

    /** Whether the token is that of a reset that can still be used. */
    public boolean isUsable(String token) {
        if (token == null) {
            return false;
        }
        final StoredReset shown = new StoredReset();
        shown.setTokenDigest(Secret.sha1(token));
        StoredReset found = (StoredReset) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return session.queryOne("reset.usable", shown,
                                        StoredReset.class);
            }
        });
        return found.getLetters() > 0;
    }

    /**
     * What is wrong with a new password, typed twice: as
     * Accounts.passwordObjections.
     */
    public Map objections(String password, String passwordAgain) {
        return Accounts.passwordObjections(password, passwordAgain);
    }

    /**
     * Uses the reset whose token this is: the account's password
     * becomes the one given, and no other reset of the account can
     * be used afterwards.
     *
     * @return the account; null if the token is not one that can
     *         be used, or no longer
     * @exception IllegalArgumentException if the password will not
     *            do; the reset is left as it was
     */
    public Account use(String token, String password) {
        Map objections = objections(password, null);
        if (!objections.isEmpty()) {
            throw new IllegalArgumentException(
                    "the password is not in order: " + objections);
        }
        if (token == null) {
            return null;
        }
        final StoredReset shown = new StoredReset();
        shown.setTokenDigest(Secret.sha1(token));
        final String digest = Password.digest(password);
        return (Account) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                StoredReset reset = (StoredReset) session.queryOne(
                        "reset.byToken", shown, StoredReset.class);
                if (reset == null) {
                    return null;
                }
                Account asked = new Account();
                asked.setAccountNo(reset.getAccountNo());
                Account account = (Account) session.queryOne(
                        "account.byNumber", asked, Account.class);
                session.update("reset.spent", reset);
                account.setPassword(digest);
                Accounts.passwordChanged(session, account);
                return account;
            }
        });
    }
}
