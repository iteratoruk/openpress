/*
 * iterator-web: answering requests from the web.
 * Copyright (C) 2000 Iterator Ltd.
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
package com.iterator.web;

import java.security.SecureRandom;

/**
 * Texts that cannot be guessed: 128 random bits as 32 hexadecimal
 * digits.  The identifier of a session is one, and whoever can
 * guess it is that reader, so java.util.Random will not do.
 *
 * <p>The generator is one for the whole program.  It takes some
 * twelve seconds to find its seed the first time it is asked;
 * ready() asks it, and is called when the program starts so that
 * the wait is not the first reader's.
 */
final class Secret {

    private static SecureRandom generator;

    private Secret() {
    }

    /** Has the generator find its seed, if it has not yet. */
    static void ready() {
        next();
    }

    static synchronized String next() {
        if (generator == null) {
            generator = new SecureRandom();
        }
        byte[] bits = new byte[16];
        generator.nextBytes(bits);
        StringBuffer text = new StringBuffer(32);
        for (int i = 0; i < bits.length; i++) {
            text.append(Character.forDigit((bits[i] >> 4) & 15, 16));
            text.append(Character.forDigit(bits[i] & 15, 16));
        }
        return text.toString();
    }
}
