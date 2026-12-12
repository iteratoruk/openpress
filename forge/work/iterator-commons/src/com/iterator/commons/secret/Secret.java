/*
 * iterator-commons: logging, I/O, string and type conversion, configuration.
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
package com.iterator.commons.secret;

import java.io.UnsupportedEncodingException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/**
 * Texts that cannot be guessed, and the digests by which they are
 * kept.  A secret is 128 random bits as 32 hexadecimal digits: the
 * identifier of a session, the token in a link sent by mail.
 * Whoever can guess one has what it guards, so java.util.Random
 * will not do.
 *
 * <p>The generator is one for the whole program.  Its seed is
 * taken from the random bits the kernel keeps and is not left for
 * Java to find, which on this JDK takes some twelve seconds and
 * sometimes does not end (note SECRET-1).  ready() makes the
 * generator, and is called when a program starts so that what
 * wait there is is not the first reader's.
 */
public final class Secret {

    /** Where Linux and the BSDs keep random bits for the asking. */
    private static final String SOURCE = "/dev/urandom";

    /** Bytes of seed: twice the 160 bits the generator keeps. */
    private static final int SEED = 40;

    private static SecureRandom generator;

    private Secret() {
    }

    /**
     * A generator seeded from a file of random bits; null if the
     * file cannot be read.
     */
    static SecureRandom seeded(java.io.File source) {
        byte[] seed = new byte[SEED];
        try {
            java.io.FileInputStream in = new java.io.FileInputStream(source);
            try {
                int have = 0;
                while (have < seed.length) {
                    int read = in.read(seed, have, seed.length - have);
                    if (read < 0) {
                        return null;
                    }
                    have += read;
                }
            } finally {
                in.close();
            }
        } catch (java.io.IOException e) {
            return null;
        }
        // Given its seed, the generator does not go looking for one.
        // mm 04.10: never "new SecureRandom()" on this JDK where there
        // is a /dev/urandom.  Sun's seed generator takes twelve
        // seconds when it works and, with native threads, sometimes
        // does not come back at all.  The kernel hands out random
        // bits for the asking.  I want those hours back.
        return new SecureRandom(seed);
    }

    /** Has the generator find its seed, if it has not yet. */
    public static void ready() {
        next();
    }

    /** A new secret. */
    public static synchronized String next() {
        if (generator == null) {
            generator = seeded(new java.io.File(SOURCE));
            if (generator == null) {
                // No such file on this system: Java finds a seed
                // by itself, slowly (SECRET-1, 2.3).
                generator = new SecureRandom();
            }
        }
        byte[] bits = new byte[16];
        generator.nextBytes(bits);
        return hexadecimal(bits);
    }

    /**
     * The SHA-1 digest of a text, taken as UTF-8, as 40 hexadecimal
     * digits.  What is kept of a secret that need only be
     * recognised again: a table that is read by the wrong person
     * then gives nothing that can be used.
     */
    public static String sha1(String text) {
        return hexadecimal(sha1(utf8(text)));
    }

    /** The SHA-1 digest of some bytes. */
    public static byte[] sha1(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-1").digest(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("this Java has no SHA-1: " + e);
        }
    }

    /** A text as the bytes of its UTF-8. */
    public static byte[] utf8(String text) {
        try {
            return text.getBytes("UTF8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("this Java has no UTF-8: " + e);
        }
    }

    /** Bytes as hexadecimal digits, two to a byte, in small letters. */
    public static String hexadecimal(byte[] bytes) {
        StringBuffer text = new StringBuffer(2 * bytes.length);
        for (int i = 0; i < bytes.length; i++) {
            text.append(Character.forDigit((bytes[i] >> 4) & 15, 16));
            text.append(Character.forDigit(bytes[i] & 15, 16));
        }
        return text.toString();
    }
}
