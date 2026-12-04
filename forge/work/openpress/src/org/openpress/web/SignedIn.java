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

import com.iterator.web.Request;
import com.iterator.web.Session;

import org.openpress.account.Account;
import org.openpress.account.Accounts;

/**
 * Who a request comes from (note ACCOUNT-2, section 4).
 */
final class SignedIn {

    /** The name under which a session carries its account's number. */
    static final String ACCOUNT = "account";

    private SignedIn() {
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
        return account;
    }
}
