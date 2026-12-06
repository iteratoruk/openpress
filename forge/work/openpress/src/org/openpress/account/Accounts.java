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
 * Persons and their accounts, and how somebody comes to have one
 * (note ACCOUNT-1).  Somebody asks, with a name, an address and a
 * password; a link is sent to the address; following the link
 * makes the person and the account.
 *
 * <pre>
 *     Map objections = accounts.objections(asked);
 *     if (objections.isEmpty()) {
 *         accounts.register(asked);
 *     }
 *     ...
 *     Account account = accounts.confirm(token);   // null: no good
 * </pre>
 *
 * The mapper of the database must have been given statements() and
 * those of iterator-queue.
 */
public class Accounts {

    private static final int LONGEST_NAME = 200;
    private static final int LONGEST_ADDRESS = 200;
    private static final int SHORTEST_PASSWORD = 8;

    private Database database;
    private String lifetime;
    private JobQueue mail = new JobQueue("mail");

    /**
     * @param secondsToConfirm how long a registration is good for
     */
    public Accounts(Database database, int secondsToConfirm) {
        this.database = database;
        this.lifetime = secondsToConfirm + " seconds";
    }

    /** The statements used here, for the mapper of the database. */
    public static StatementFile statements() {
        return Tables.file(Accounts.class, "accounts.sql");
    }

    /**
     * What is wrong with what somebody gave when asking for an
     * account: for each of "name", "address", "password" and
     * "passwordAgain" that has a fault, words for the person who
     * typed it.  Empty when all is in order.
     */
    public Map objections(Registration asked) {
        Map objections = new HashMap();
        String name = trimmed(asked.getName());
        if (name.length() == 0) {
            objections.put("name", "Please give the name you wish to be"
                                   + " known by.");
        } else if (name.length() > LONGEST_NAME) {
            objections.put("name", "That is too long for us: "
                    + LONGEST_NAME + " characters is the most.");
        }
        String address = trimmed(asked.getAddress());
        if (address.length() == 0) {
            objections.put("address", "Please give your mail address.");
        } else if (!isAddress(address)) {
            objections.put("address", "That is not a mail address as we"
                    + " know them: we expect something like"
                    + " name@university.ac.uk.");
        }
        objections.putAll(passwordObjections(asked.getPassword(),
                                             asked.getPasswordAgain()));
        return objections;
    }

    /**
     * What is wrong with a password somebody chose, under "password"
     * and "passwordAgain".  The second typing is not looked at when
     * it is null.
     */
    public static Map passwordObjections(String password, String again) {
        Map objections = new HashMap();
        if (password == null || password.length() < SHORTEST_PASSWORD) {
            objections.put("password", "A password needs at least "
                    + SHORTEST_PASSWORD + " characters.");
        } else if (again != null && !password.equals(again)) {
            objections.put("passwordAgain", "The two passwords are not"
                    + " the same.  Please type both again.");
        }
        return objections;
    }

    /** Something, one "@", and a domain with a dot inside it. */
    public static boolean isAddress(String address) {
        if (address.length() > LONGEST_ADDRESS) {
            return false;
        }
        for (int i = 0; i < address.length(); i++) {
            char c = address.charAt(i);
            if (c <= ' ' || c > '~') {
                return false;
            }
        }
        int at = address.indexOf('@');
        if (at < 1 || at != address.lastIndexOf('@')) {
            return false;
        }
        String domain = address.substring(at + 1);
        int dot = domain.indexOf('.');
        return dot > 0 && !domain.endsWith(".") && domain.indexOf("..") < 0;
    }

    /**
     * Stores a registration and queues the message that carries its
     * token to the address; or, if the address has an account,
     * queues a message that says so and stores nothing.  Whoever
     * calls cannot tell which.
     *
     * @exception IllegalArgumentException if objections(asked) is
     *            not empty
     */
    public void register(Registration asked) {
        Map objections = objections(asked);
        if (!objections.isEmpty()) {
            throw new IllegalArgumentException(
                    "the registration is not in order: " + objections);
        }
        final String token = Secret.next();
        final StoredRegistration stored = new StoredRegistration();
        stored.setName(trimmed(asked.getName()));
        stored.setAddress(trimmed(asked.getAddress()));
        stored.setAddressKey(key(asked.getAddress()));
        stored.setPassword(Password.digest(asked.getPassword()));
        stored.setTokenDigest(Secret.sha1(token));
        stored.setLifetime(lifetime);
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                Map message = new HashMap();
                message.put("to", stored.getAddress());
                if (byAddress(session, stored.getAddressKey()) != null) {
                    message.put("message", "already-registered");
                } else {
                    session.update("registration.insert", stored);
                    message.put("message", "registration");
                    message.put("name", stored.getName());
                    message.put("token", token);
                }
                Job job = new Job();
                job.writeBody(message);
                mail.put(session, job);
                return null;
            }
        });
    }

    /**
     * Confirms the registration whose token this is: makes the
     * person and their account.
     *
     * @return the account; null if the token is not one that can
     *         be used, or no longer
     */
    public Account confirm(String token) {
        if (token == null) {
            return null;
        }
        final StoredRegistration shown = new StoredRegistration();
        shown.setTokenDigest(Secret.sha1(token));
        return (Account) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                StoredRegistration registration = (StoredRegistration)
                        session.queryOne("registration.byToken", shown,
                                         StoredRegistration.class);
                if (registration == null) {
                    return null;
                }
                session.update("registration.used", registration);
                if (byAddress(session, registration.getAddressKey())
                        != null) {
                    // Another registration of the address got there
                    // first.
                    return null;
                }
                return open(session, registration);
            }
        });
    }

    /**
     * The account of an address, whatever its capitals; null if it
     * has none.
     */
    public Account find(final String address) {
        if (address == null) {
            return null;
        }
        return (Account) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return byAddress(session, key(address));
            }
        });
    }

    /**
     * The account of that number; null if there is none.  It may be
     * in any state.
     */
    public Account numbered(int accountNo) {
        final Account asked = new Account();
        asked.setAccountNo(accountNo);
        return (Account) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return session.queryOne("account.byNumber", asked,
                                        Account.class);
            }
        });
    }

    /** The person whose account it is. */
    public Person person(Account account) {
        final Person asked = new Person();
        asked.setPersonNo(account.getPersonNo());
        return (Person) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return session.queryOne("person.byNumber", asked,
                                        Person.class);
            }
        });
    }

    // What follows is done within a transaction.

    static Account byAddress(DatabaseSession session, String key) {
        Account asked = new Account();
        asked.setAddressKey(key);
        return (Account) session.queryOne("account.byAddress", asked,
                                          Account.class);
    }

    /** Makes the person of a registration and their account. */
    private static Account open(DatabaseSession session,
                                StoredRegistration registration) {
        Person person = (Person) session.queryOne("person.nextNumber", null,
                                                  Person.class);
        person.setName(registration.getName());
        session.update("person.insert", person);

        Account account = (Account) session.queryOne("account.nextNumber",
                null, Account.class);
        account.setPersonNo(person.getPersonNo());
        account.setAddress(registration.getAddress());
        account.setAddressKey(registration.getAddressKey());
        account.setPassword(registration.getPassword());
        session.update("account.insert", stateless(account));
        happened(session, account, AccountEvent.OPENED, Account.ACTIVE);
        return account;
    }

    /** An account must be stored in some state; happened() sets it. */
    private static Account stateless(Account account) {
        account.setState("");
        return account;
    }

    /**
     * Adds to an account's history and sets its state, together:
     * the only place either is written.
     */
    private static void happened(DatabaseSession session, Account account,
                                 String event, String state) {
        AccountEvent happened = new AccountEvent();
        happened.setAccountNo(account.getAccountNo());
        happened.setEvent(event);
        happened.setState(state);
        session.update("accountEvent.insert", happened);
        account.setState(state);
        session.update("account.setState", account);
    }

    /**
     * Gives an account the password whose digest it now carries, and
     * says so in its history (note ACCOUNT-3, 4.2).
     */
    static void passwordChanged(DatabaseSession session, Account account) {
        session.update("account.setPassword", account);
        happened(session, account, AccountEvent.PASSWORD_CHANGED,
                 account.getState());
    }

    // And this needs none.

    private static String trimmed(String text) {
        return text == null ? "" : text.trim();
    }

    /** An address as it is looked for: in small letters. */
    public static String key(String address) {
        return trimmed(address).toLowerCase();
    }
}
