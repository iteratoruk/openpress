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

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import com.iterator.commons.StringUtil;
import com.iterator.commons.secret.Secret;

/**
 * What is kept of a password: a digest, made with a salt and made
 * slowly, from which the password is not to be had (note ACCOUNT-1,
 * section 7).
 *
 * <pre>
 *     account.setPassword(Password.digest(typed));
 *     ...
 *     if (Password.matches(account.getPassword(), typed)) {
 * </pre>
 *
 * What is stored says how it was made: sha1$1000$SALT$DIGEST.
 */
public final class Password {

    private static final String SCHEME = "sha1";

    /** For new passwords.  Old ones keep the number they say. */
    private static final int ROUNDS = 1000;

    /** The salt of the digest that nobody's password has. */
    private static final String NO_SALT = "00000000000000000000000000000000";

    private Password() {
    }

    /** What to store of a password. */
    public static String digest(String password) {
        return digest(password, ROUNDS);
    }

    static String digest(String password, int rounds) {
        String salt = Secret.next();
        return SCHEME + "$" + rounds + "$" + salt + "$"
                + rounds(salt, password, rounds);
    }

    /**
     * Whether a password offered is the one that was digested.
     * What is not a digest that can be read here matches nothing.
     *
     * @param stored what digest() gave when the password was set
     */
    public static boolean matches(String stored, String password) {
        if (stored == null || password == null) {
            return false;
        }
        String[] parts = StringUtil.split(stored, '$');
        if (parts.length != 4 || !parts[0].equals(SCHEME)) {
            return false;
        }
        int rounds;
        try {
            rounds = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return false;
        }
        if (rounds < 1) {
            return false;
        }
        return rounds(parts[2], password, rounds).equals(parts[3]);
    }

    /**
     * Tries a password where there is nothing to try it against, as
     * when an address has no account: it matches nothing, and takes
     * as long over it as matches() does (note ACCOUNT-2, 3.3).
     */
    public static boolean matchesNone(String password) {
        rounds(NO_SALT, password == null ? "" : password, ROUNDS);
        return false;
    }

    /**
     * d(1) = SHA-1(salt, password); d(n) = SHA-1(d(n-1), password);
     * the answer is d(rounds) in hexadecimal.
     */
    private static String rounds(String salt, String password, int rounds) {
        // One digest for all the rounds: asking for it is far
        // slower than using it.
        MessageDigest sha1;
        try {
            sha1 = MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("this Java has no SHA-1: " + e);
        }
        byte[] typed = Secret.utf8(password);
        sha1.update(Secret.utf8(salt));
        byte[] digest = sha1.digest(typed);
        for (int n = 2; n <= rounds; n++) {
            sha1.update(digest);
            digest = sha1.digest(typed);
        }
        return Secret.hexadecimal(digest);
    }
}
