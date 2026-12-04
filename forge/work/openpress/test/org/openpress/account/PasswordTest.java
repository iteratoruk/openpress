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

import junit.framework.TestCase;

import com.iterator.commons.StringUtil;
import com.iterator.commons.secret.Secret;

/**
 * Note ACCOUNT-1, section 7.
 */
public class PasswordTest extends TestCase {

    public PasswordTest(String name) {
        super(name);
    }

    /** 7.4 */
    public void testWhatIsStoredSaysHowItWasMade() {
        String[] parts = StringUtil.split(Password.digest("correct horse"),
                                          '$');
        assertEquals(4, parts.length);
        assertEquals("sha1", parts[0]);
        assertEquals("1000", parts[1]);
        assertEquals(32, parts[2].length());
        assertEquals(40, parts[3].length());
    }

    /** 7.1 */
    public void testThePasswordIsNotInWhatIsStored() {
        assert(Password.digest("correct horse").indexOf("correct") < 0);
    }

    /** 7.2 */
    public void testTheSamePasswordTwiceGivesDifferentDigests() {
        assert(!Password.digest("correct horse")
                .equals(Password.digest("correct horse")));
    }

    /** 7.1 */
    public void testThePasswordMatchesItsDigestAndNoOtherDoes() {
        String stored = Password.digest("correct horse");
        assert(Password.matches(stored, "correct horse"));
        assert(!Password.matches(stored, "correct horsf"));
        assert(!Password.matches(stored, "Correct horse"));
        assert(!Password.matches(stored, "correct horse "));
        assert(!Password.matches(stored, ""));
    }

    /** 7.3: characters outside ASCII are part of a password. */
    public void testAPasswordOutsideAscii() {
        String cafe = "caf" + (char) 233 + " noir";
        String stored = Password.digest(cafe);
        assert(Password.matches(stored, cafe));
        assert(!Password.matches(stored, "cafe noir"));
        assert(!Password.matches(stored, "caf? noir"));
    }

    /** 7.3: worked by hand for one round and for two. */
    public void testTheRoundsAreAsTheNoteHasThem() {
        String one = Secret.hexadecimal(Secret.sha1(
                Secret.utf8("0a0bpass")));
        assert(Password.matches("sha1$1$0a0b$" + one, "pass"));

        byte[] first = Secret.sha1(Secret.utf8("0a0bpass"));
        byte[] again = new byte[first.length + 4];
        System.arraycopy(first, 0, again, 0, first.length);
        System.arraycopy(Secret.utf8("pass"), 0, again, first.length, 4);
        String two = Secret.hexadecimal(Secret.sha1(again));
        assert(Password.matches("sha1$2$0a0b$" + two, "pass"));
        assert(!Password.matches("sha1$1$0a0b$" + two, "pass"));
    }

    /** 7.4: tried by the rounds written there. */
    public void testADigestOfOtherRoundsStillMatches() {
        String few = Password.digest("correct horse", 10);
        assert(few.startsWith("sha1$10$"));
        assert(Password.matches(few, "correct horse"));
        assert(!Password.matches(few, "wrong horse"));
    }

    /** 7.4: what we cannot read matches nothing. */
    public void testWhatIsNotADigestMatchesNothing() {
        assert(!Password.matches("", "x"));
        assert(!Password.matches("correct horse", "correct horse"));
        assert(!Password.matches("md5$1000$0a0b$00", "x"));
        assert(!Password.matches("sha1$many$0a0b$00", "x"));
        assert(!Password.matches("sha1$0$0a0b$00", "x"));
        assert(!Password.matches(null, "x"));
    }

    /** ACCOUNT-2, 3.3 */
    public void testTryingAPasswordAgainstNothingTakesAsLong() {
        String stored = Password.digest("analytical engine");
        Password.matches(stored, "warming up");
        Password.matchesNone("warming up");
        long began = System.currentTimeMillis();
        for (int i = 0; i < 20; i++) {
            assert(!Password.matches(stored, "not the password"));
        }
        long real = System.currentTimeMillis() - began;
        began = System.currentTimeMillis();
        for (int i = 0; i < 20; i++) {
            assert(!Password.matchesNone("not the password"));
        }
        long none = System.currentTimeMillis() - began;
        assert("against a digest " + real + " ms, against nothing " + none + " ms",
               none * 2 >= real && none <= real * 2);
    }
}
