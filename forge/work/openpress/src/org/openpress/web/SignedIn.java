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

import com.iterator.commons.secret.Secret;
import com.iterator.web.Request;
import com.iterator.web.Response;
import com.iterator.web.Session;

import org.openpress.account.Account;
import org.openpress.account.Accounts;

/**
 * Who a request comes from (note ACCOUNT-2, section 4).
 */
final class SignedIn {

    /** The name under which a session carries its account's number. */
    static final String ACCOUNT = "account";

    /**
     * The name under which it carries the mark of the password it
     * was signed in with (note ACCOUNT-3, 4.5).
     */
    static final String PASSWORD = "password";

    /**
     * The name under which a session carries the path the reader was
     * going to when they were asked to sign in (SUBMIT-1, 4.1).
     */
    static final String THEN = "then";

    private SignedIn() {
    }

    /**
     * Sends a reader who is not signed in to sign in, and remembers
     * where they were going.
     */
    static Response signInFirst(Request request, String path) {
        Session session = request.getSession();
        if (session == null) {
            session = request.beginSession();
        }
        session.put(THEN, path);
        return Response.redirect("/sign-in");
    }

    /**
     * Where to send a reader who has just signed in: where they were
     * going, if that is a path of this site, or their account.
     *
     * @param session the session they had before signing in, or null
     */
    static String then(Session session) {
        String then = session == null ? null : session.get(THEN);
        if (then == null || !then.startsWith("/") || then.startsWith("//")
                || then.indexOf('\\') >= 0) {
            return "/account";
        }
        return then;
    }

    /**
     * The account the request's session is signed in to; null if
     * it has no session, the session carries none, or the account
     * is no longer active.  The account is read afresh each time.
     */
    static Account account(Request request, Accounts accounts) {
        Session session = request.getSession();
        String number = session == null ? null : session.get(ACCOUNT);
        if (number == null) {
            return null;
        }
        Account account;
        try {
            account = accounts.numbered(Integer.parseInt(number));
        } catch (NumberFormatException e) {
            return null;
        }
        if (account == null || !Account.ACTIVE.equals(account.getState())) {
            return null;
        }
        // The password has been changed since: this session is not
        // believed any longer.
        if (!mark(account).equals(session.get(PASSWORD))) {
            return null;
        }
        return account;
    }

    /** Makes the session one that is signed in to the account. */
    static void signIn(Session session, Account account) {
        session.put(ACCOUNT, String.valueOf(account.getAccountNo()));
        session.put(PASSWORD, mark(account));
    }

    /**
     * The SHA-1 of what we store for the password: it changes when
     * the password does and tells nobody anything.
     */
    private static String mark(Account account) {
        return Secret.sha1(account.getPassword());
    }
}
