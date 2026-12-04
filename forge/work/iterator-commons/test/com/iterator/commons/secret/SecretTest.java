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

import junit.framework.TestCase;

/**
 * Note SECRET-1.
 */
public class SecretTest extends TestCase {

    public SecretTest(String name) {
        super(name);
    }

    private void mustBeHexadecimal(String text) {
        for (int i = 0; i < text.length(); i++) {
            if ("0123456789abcdef".indexOf(text.charAt(i)) < 0) {
                fail(text + " is not all hexadecimal digits");
            }
        }
    }

    /** 2.1 */
    public void testASecretIs128BitsAs32HexadecimalDigits() {
        String secret = Secret.next();
        assertEquals(32, secret.length());
        mustBeHexadecimal(secret);
    }

    /** 2.1 */
    public void testNoTwoAreAlike() {
        java.util.Set seen = new java.util.HashSet();
        for (int i = 0; i < 200; i++) {
            assert("the same secret twice", seen.add(Secret.next()));
        }
    }

    /** 2.2 */
    public void testReadyMayBeCalledAnyNumberOfTimes() {
        Secret.ready();
        Secret.ready();
        assertEquals(32, Secret.next().length());
    }

    /** 3.1: the test vectors of FIPS 180-1. */
    public void testTheSha1OfATextAsHexadecimalDigits() {
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d",
                     Secret.sha1("abc"));
        assertEquals("84983e441c3bd26ebaae4aa1f95129e5e54670f1",
                     Secret.sha1("abcdbcdecdefdefgefghfghighijhijk"
                                 + "ijkljklmklmnlmnomnopnopq"));
        assertEquals("da39a3ee5e6b4b0d3255bfef95601890afd80709",
                     Secret.sha1(""));
    }

    /** 3.2: characters outside ASCII are digested as UTF-8. */
    public void testTheSha1OfATextIsOfItsUtf8() {
        String cafe = "caf" + (char) 233;
        assert(!Secret.sha1(cafe).equals(Secret.sha1("caf?")));
        assertEquals(Secret.sha1(cafe), Secret.sha1("caf" + (char) 233));
        assertEquals(40, Secret.sha1(cafe).length());
    }

    /** 2.2 */
    public void testWhereTheSystemKeepsRandomBitsTheGeneratorIsReadyAtOnce()
            throws Exception {
        java.io.File source = new java.io.File("/dev/urandom");
        assert("this machine has no /dev/urandom", source.exists());
        long began = System.currentTimeMillis();
        java.security.SecureRandom generator = Secret.seeded(source);
        byte[] bits = new byte[16];
        generator.nextBytes(bits);
        long took = System.currentTimeMillis() - began;
        assert("it took " + took + " ms", took < 3000);
    }

    /** 2.2 */
    public void testTwoGeneratorsSeededSoDoNotAgree() throws Exception {
        java.io.File source = new java.io.File("/dev/urandom");
        byte[] one = new byte[16];
        byte[] other = new byte[16];
        Secret.seeded(source).nextBytes(one);
        Secret.seeded(source).nextBytes(other);
        assert(!Secret.hexadecimal(one).equals(Secret.hexadecimal(other)));
    }

    /** 2.2 */
    public void testASourceThatCannotBeReadIsNoGenerator() {
        assert(Secret.seeded(new java.io.File("/no/such/source")) == null);
    }
}
