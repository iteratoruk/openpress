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

/**
 * What became of one attempt to sign in (note ACCOUNT-2, section 3).
 */
public final class Attempt {

    private final Account account;

    private final boolean refusedForNow;

    Attempt(Account account, boolean refusedForNow) {
        this.account = account;
        this.refusedForNow = refusedForNow;
    }

    /** Whether the address and password were those of an account. */
    public boolean isAccepted() {
        return account != null;
    }

    /** The account signed in to; null unless the attempt was accepted. */
    public Account getAccount() {
        return account;
    }

    /**
     * Whether the attempt was not even tried, there having been too
     * many failures for the address of late.
     */
    public boolean isRefusedForNow() {
        return refusedForNow;
    }
}
