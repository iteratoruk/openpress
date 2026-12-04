/*
 * iterator-mail: a message, and the sending of it by mail.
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
package com.iterator.mail;

import junit.framework.TestCase;

/**
 * Section numbers are those of the note doc/mail.txt.
 */
public class MessageTest extends TestCase {

    private static final String CRLF = "\r\n";

    private static final Mailbox PRESS =
        new Mailbox("Open Press", "press@openpress.example.org");

    private static final Mailbox ADA =
        new Mailbox("Ada Lovelace", "ada@example.ac.uk");

    /** L with stroke, which ISO-8859-1 has not. */
    private static final char L_STROKE = (char) 0x141;

    private static final char E_ACUTE = (char) 233;

    public MessageTest(String name) {
        super(name);
    }

    private String written(String subject, String text) {
        return new Message(PRESS, ADA, subject, text).written();
    }

    /** The header of that name, with any lines it continues on. */
    private String header(String written, String name) {
        int blank = written.indexOf(CRLF + CRLF);
        assert("no empty line after the headers of " + written, blank >= 0);
        String all = CRLF + written.substring(0, blank);
        int at = all.indexOf(CRLF + name + ": ");
        assert("no header " + name + " in " + written, at >= 0);
        int end = all.indexOf(CRLF, at + 2);
        while (end >= 0 && end + 2 < all.length() && all.charAt(end + 2) == ' ') {
            end = all.indexOf(CRLF, end + 2);
        }
        if (end < 0) {
            end = all.length();
        }
        return all.substring(at + 2 + name.length() + 2, end);
    }

    private String body(String written) {
        assert("no empty line after the headers of " + written, written.indexOf(CRLF + CRLF) >= 0);
        return written.substring(written.indexOf(CRLF + CRLF) + 4);
    }

    private void refused(String address) {
        try {
            new Mailbox(address);
        } catch (IllegalArgumentException e) {
            return;
        }
        fail("accepted the address " + address);
    }

    /** Undoes quoted-printable, for texts whose bytes are all one character each. */
    private String unquoted(String body) {
        StringBuffer out = new StringBuffer();
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '=' && body.startsWith(CRLF, i + 1)) {
                i += 2;
            } else if (c == '=') {
                out.append((char) Integer.parseInt(body.substring(i + 1, i + 3), 16));
                i += 2;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private void assertLinesNoLongerThan(int limit, String text) {
        int from = 0;
        while (from < text.length()) {
            int end = text.indexOf(CRLF, from);
            assert("a line does not end in CR LF: " + text, end >= 0);
            assert("line of " + (end - from) + ": " + text.substring(from, end), end - from <= limit);
            from = end + 2;
        }
    }

    // 3. The message

    /** 3.2 */
    public void testAnAddressThatCouldNotBeOneIsAMistakeInTheProgram() {
        refused("ada lovelace@example.ac.uk");
        refused("ada.example.ac.uk");
        refused("<ada@example.ac.uk>");
        refused("ada@example.ac.uk\r\nBcc: all@example.org");
        refused("ad" + E_ACUTE + "@example.ac.uk");
        refused("");
        refused(null);
    }

    /** 3.3 */
    public void testALineBreakInANameCannotBeginAHeader() {
        Mailbox to = new Mailbox("Ada\r\nBcc: all@example.org", "ada@example.ac.uk");
        String written = new Message(PRESS, to, "Hello", "Hello.\n").written();
        assertEquals("\"Ada  Bcc: all@example.org\" <ada@example.ac.uk>", header(written, "To"));
        assert(written, written.indexOf(CRLF + "Bcc") < 0);
    }

    /** 3.3 */
    public void testALineBreakInASubjectCannotBeginAHeader() {
        String written = written("Hello\nBcc: all@example.org", "Hello.\n");
        assertEquals("Hello Bcc: all@example.org", header(written, "Subject"));
    }

    // 4. The written form

    /** 4.1, 4.3 */
    public void testAPlainMessageIsWrittenPlainly() {
        assertEquals(
            "From: Open Press <press@openpress.example.org>" + CRLF
            + "To: Ada Lovelace <ada@example.ac.uk>" + CRLF
            + "Subject: Your account" + CRLF
            + "MIME-Version: 1.0" + CRLF
            + "Content-Type: text/plain; charset=US-ASCII" + CRLF
            + "Content-Transfer-Encoding: 7bit" + CRLF
            + CRLF
            + "Dear Ada," + CRLF
            + CRLF
            + "Welcome." + CRLF,
            written("Your account", "Dear Ada,\n\nWelcome.\n"));
    }

    /** 4.1 */
    public void testAMailboxWithoutANameIsItsAddress() {
        String written = new Message(PRESS, new Mailbox("ada@example.ac.uk"), "Hello", "Hello.\n").written();
        assertEquals("ada@example.ac.uk", header(written, "To"));
    }

    /** 4.1 */
    public void testSeveralMailboxesAreWrittenOneToALine() {
        Mailbox[] to = { ADA, new Mailbox("babbage@example.ac.uk") };
        String written = new Message(PRESS, to, "Hello", "Hello.\n").written();
        assertEquals("Ada Lovelace <ada@example.ac.uk>," + CRLF + " babbage@example.ac.uk",
                     header(written, "To"));
    }

    /** 3.1 */
    public void testAMessageIsToSomebody() {
        try {
            new Message(PRESS, new Mailbox[0], "Hello", "Hello.\n");
        } catch (IllegalArgumentException e) {
            return;
        }
        fail("a message to nobody was made");
    }

    /** 4.2, 4.3 */
    public void testATextThatLatin1HoldsIsSentInLatin1() {
        String written = written("Coffee", "The caf" + E_ACUTE + " is open.\n");
        assertEquals("text/plain; charset=ISO-8859-1", header(written, "Content-Type"));
        assertEquals("quoted-printable", header(written, "Content-Transfer-Encoding"));
        assertEquals("The caf=E9 is open." + CRLF, body(written));
    }

    /** 4.2, 4.3 */
    public void testATextThatLatin1DoesNotHoldIsSentInUtf8() {
        String written = written("Greetings", "Dear Professor " + L_STROKE + "ukasiewicz,\n");
        assertEquals("text/plain; charset=UTF-8", header(written, "Content-Type"));
        assertEquals("quoted-printable", header(written, "Content-Transfer-Encoding"));
        assertEquals("Dear Professor =C5=81ukasiewicz," + CRLF, body(written));
    }

    /** 4.2: 128 to 159 are controls in ISO-8859-1, and something else on a PC. */
    public void testTheCharactersFrom128To159AreNotLatin1() {
        String written = written("Hello", "A dash " + (char) 150 + " perhaps.\n");
        assertEquals("text/plain; charset=UTF-8", header(written, "Content-Type"));
    }

    /** 4.2: each part has the plainest character set that holds it. */
    public void testTheSubjectDoesNotDecideTheCharacterSetOfTheText() {
        String written = written("Caf" + E_ACUTE, "Plain words.\n");
        assertEquals("text/plain; charset=US-ASCII", header(written, "Content-Type"));
        assertEquals("7bit", header(written, "Content-Transfer-Encoding"));
    }

    /** 4.3 */
    public void testALongLineIsBrokenSoftly() {
        StringBuffer line = new StringBuffer();
        for (int i = 0; i < 20; i++) {
            line.append("word" + i + " and ");
        }
        String text = line + "\nShort.\n";
        String written = written("Hello", text);
        assertEquals("text/plain; charset=US-ASCII", header(written, "Content-Type"));
        assertEquals("quoted-printable", header(written, "Content-Transfer-Encoding"));
        assertLinesNoLongerThan(76, body(written));
        assertEquals(line + CRLF + "Short." + CRLF, unquoted(body(written)));
    }

    /** 4.3 */
    public void testALineOf76CharactersIsLeftAlone() {
        StringBuffer line = new StringBuffer();
        for (int i = 0; i < 76; i++) {
            line.append('x');
        }
        String written = written("Hello", line + "\n");
        assertEquals("7bit", header(written, "Content-Transfer-Encoding"));
        assertEquals(line + CRLF, body(written));
    }

    /** 4.3 */
    public void testWhatQuotedPrintableWouldMistakeIsEncoded() {
        String written = written("Hello", "caf" + E_ACUTE + " = coffee \nand\ttab\t\n");
        assertEquals("caf=E9 =3D coffee=20" + CRLF + "and\ttab=09" + CRLF, body(written));
    }

    /** 4.3 */
    public void testACharacterOfSeveralBytesIsNotDividedBetweenLines() {
        StringBuffer line = new StringBuffer();
        for (int i = 0; i < 40; i++) {
            line.append(L_STROKE);
        }
        String body = body(written("Hello", "x" + line + "\n"));
        assertLinesNoLongerThan(76, body);
        int from = 0;
        while (from < body.length()) {
            int end = body.indexOf(CRLF, from);
            String one = body.substring(from, end);
            if (one.endsWith("=")) {
                one = one.substring(0, one.length() - 1);
            }
            if (one.startsWith("x")) {
                one = one.substring(1);
            }
            assert("a character is divided: " + one, one.length() % 6 == 0);
            from = end + 2;
        }
    }

    /** 4.4 */
    public void testANameInLatin1IsWrittenAsAnEncodedWord() {
        Mailbox to = new Mailbox("Jos" + E_ACUTE + " Ram" + (char) 243 + "n", "jose@example.es");
        String written = new Message(PRESS, to, "Hello", "Hello.\n").written();
        assertEquals("=?ISO-8859-1?Q?Jos=E9_Ram=F3n?= <jose@example.es>", header(written, "To"));
    }

    /** 4.4 */
    public void testASubjectOutsideLatin1IsWrittenInUtf8() {
        String written = written("For " + L_STROKE + "ukasiewicz?", "Hello.\n");
        assertEquals("=?UTF-8?Q?For_=C5=81ukasiewicz=3F?=", header(written, "Subject"));
    }

    /** 4.4 */
    public void testALongSubjectIsSeveralEncodedWords() {
        StringBuffer subject = new StringBuffer();
        for (int i = 0; i < 30; i++) {
            subject.append(L_STROKE).append('o');
        }
        String header = header(written(subject.toString(), "Hello.\n"), "Subject");
        StringBuffer bytes = new StringBuffer();
        int from = 0;
        int words = 0;
        while (from < header.length()) {
            int end = header.indexOf(CRLF + " ", from);
            if (end < 0) {
                end = header.length();
            }
            String word = header.substring(from, end);
            assert("an encoded word of " + word.length() + ": " + word, word.length() <= 75);
            assert(word, word.startsWith("=?UTF-8?Q?") && word.endsWith("?="));
            String inside = word.substring(10, word.length() - 2);
            assert("a character is divided: " + inside, inside.length() % 7 == 0);
            bytes.append(inside);
            words++;
            from = end + 3;
        }
        assert("only " + words + " word", words > 1);
        StringBuffer want = new StringBuffer();
        for (int i = 0; i < 30; i++) {
            want.append("=C5=81o");
        }
        assertEquals(want.toString(), bytes.toString());
    }

    /** 4.4 */
    public void testANameWithMarksInItIsQuoted() {
        Mailbox to = new Mailbox("Lovelace, Ada \"the Countess\" \\ King", "ada@example.ac.uk");
        String written = new Message(PRESS, to, "Hello", "Hello.\n").written();
        assertEquals("\"Lovelace, Ada \\\"the Countess\\\" \\\\ King\" <ada@example.ac.uk>",
                     header(written, "To"));
    }

    /** 4.5 */
    public void testEveryLineEndsInCrLfHoweverTheTextWasTyped() {
        assertEquals("one" + CRLF + "two" + CRLF + "three" + CRLF + CRLF + "four" + CRLF,
                     body(written("Hello", "one\ntwo\rthree\r\n\r\nfour")));
    }
}
