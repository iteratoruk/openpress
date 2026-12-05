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

import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.List;

/**
 * The writing of the parts of a message as RFC 822, RFC 2045 and
 * RFC 2047 want them.  Note MAIL-1, section 4.
 */
final class Written {

    static final String CRLF = "\r\n";

    private static final String ASCII = "US-ASCII";

    private static final String LATIN_1 = "ISO-8859-1";

    private static final String UTF_8 = "UTF-8";

    /** The longest line of a text, and of quoted-printable. */
    private static final int LINE = 76;

    /** The longest encoded word. */
    private static final int WORD = 75;

    /** The marks RFC 822 allows in a word of a name. */
    private static final String MARKS_IN_A_WORD = "!#$%&'*+-/=?^_`{|}~";

    /** The marks RFC 2047 allows as themselves in an encoded word of a name. */
    private static final String MARKS_IN_AN_ENCODED_WORD = "!*+-/";

    private static final String HEX = "0123456789ABCDEF";

    private Written() {
    }

    /** A text with every control character made a space (3.3). */
    static String onOneLine(String text) {
        StringBuffer out = new StringBuffer(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            out.append(c < ' ' || c == 127 ? ' ' : c);
        }
        return out.toString();
    }

    /** A mailbox as a header has it (4.4). */
    static String mailbox(Mailbox mailbox) {
        String name = mailbox.getName();
        if (name == null) {
            return mailbox.getAddress();
        }
        return phrase(name) + " <" + mailbox.getAddress() + ">";
    }

    /** A subject as a header has it (4.4). */
    static String unstructured(String text) {
        String set = characterSet(text);
        return set == ASCII ? text : encodedWords(text, set);
    }

    private static String phrase(String name) {
        String set = characterSet(name);
        if (set != ASCII) {
            return encodedWords(name, set);
        }
        boolean plain = true;
        for (int i = 0; i < name.length() && plain; i++) {
            char c = name.charAt(i);
            plain = c == ' ' || isLetterOrDigit(c) || MARKS_IN_A_WORD.indexOf(c) >= 0;
        }
        if (plain) {
            return name;
        }
        StringBuffer out = new StringBuffer("\"");
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '"' || c == '\\') {
                out.append('\\');
            }
            out.append(c);
        }
        return out.append('"').toString();
    }

    /**
     * The plainest character set that holds a text (4.2).  The
     * three names are always these very objects.
     */
    private static String characterSet(String text) {
        String set = ASCII;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 256 || (c >= 128 && c < 160)) {
                return UTF_8;
            }
            if (c >= 128) {
                set = LATIN_1;
            }
        }
        return set;
    }

    private static boolean isLetterOrDigit(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
    }

    /**
     * The characters of a text, each as it is written in an
     * encoding: itself if it is in the string of those that may
     * stand for themselves, "=XX" for each of its bytes if not.  A
     * character is one element, so that none is ever divided.
     */
    private static String[] pieces(String text, String set, boolean inAWord) {
        List pieces = new ArrayList();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            String one = String.valueOf(c);
            if (c >= 0xD800 && c < 0xDC00 && i + 1 < text.length()
                    && text.charAt(i + 1) >= 0xDC00 && text.charAt(i + 1) < 0xE000) {
                one = text.substring(i, i + 2);
                i++;
            }
            boolean itself;
            if (inAWord) {
                itself = isLetterOrDigit(c) || MARKS_IN_AN_ENCODED_WORD.indexOf(c) >= 0;
            } else {
                itself = (c >= ' ' && c < 127 && c != '=') || c == '\t';
            }
            if (itself) {
                pieces.add(one);
            } else if (inAWord && c == ' ') {
                pieces.add("_");
            } else {
                byte[] bytes = bytes(one, set);
                StringBuffer hex = new StringBuffer();
                for (int b = 0; b < bytes.length; b++) {
                    hex.append('=').append(HEX.charAt((bytes[b] >> 4) & 15)).append(HEX.charAt(bytes[b] & 15));
                }
                pieces.add(hex.toString());
            }
        }
        return (String[]) pieces.toArray(new String[pieces.size()]);
    }

    private static byte[] bytes(String text, String set) {
        try {
            return text.getBytes(set == UTF_8 ? "UTF8" : "8859_1");
        } catch (UnsupportedEncodingException e) {
            throw new RuntimeException("this Java lacks an encoding every Java has: " + e);
        }
    }

    /** A text as encoded words in the Q encoding (RFC 2047). */
    private static String encodedWords(String text, String set) {
        String opening = "=?" + set + "?Q?";
        int room = WORD - opening.length() - 2;
        String[] pieces = pieces(text, set, true);
        StringBuffer out = new StringBuffer(opening);
        int used = 0;
        for (int i = 0; i < pieces.length; i++) {
            if (used + pieces[i].length() > room) {
                out.append("?=").append(CRLF).append(' ').append(opening);
                used = 0;
            }
            out.append(pieces[i]);
            used += pieces[i].length();
        }
        return out.append("?=").toString();
    }

    /**
     * Appends the two headers that say how the text is written,
     * the empty line, and the text (4.2, 4.3, 4.5).
     */
    static void text(String text, StringBuffer out) {
        String[] lines = lines(text);
        String set = characterSet(text);
        boolean asItIs = set == ASCII;
        for (int i = 0; i < lines.length && asItIs; i++) {
            asItIs = lines[i].length() <= LINE;
            for (int c = 0; c < lines[i].length() && asItIs; c++) {
                char ch = lines[i].charAt(c);
                asItIs = ch >= ' ' || ch == '\t';
                if (ch == 127) {
                    asItIs = false;
                }
            }
        }
        out.append("Content-Type: text/plain; charset=").append(set).append(CRLF);
        out.append("Content-Transfer-Encoding: ").append(asItIs ? "7bit" : "quoted-printable").append(CRLF);
        out.append(CRLF);
        for (int i = 0; i < lines.length; i++) {
            if (asItIs) {
                out.append(lines[i]);
            } else {
                quotedPrintable(lines[i], set, out);
            }
            out.append(CRLF);
        }
    }

    /** The lines of a text, whether they end in LF, CR or both. */
    private static String[] lines(String text) {
        List lines = new ArrayList();
        int from = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\r') {
                lines.add(text.substring(from, i));
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                from = i + 1;
            }
        }
        if (from < text.length()) {
            lines.add(text.substring(from));
        }
        return (String[]) lines.toArray(new String[lines.size()]);
    }

    /** One line of a text in quoted-printable (RFC 2045, 6.7). */
    private static void quotedPrintable(String line, String set, StringBuffer out) {
        String[] pieces = pieces(line, set, false);
        if (pieces.length > 0) {
            String last = pieces[pieces.length - 1];
            if (" ".equals(last)) {
                pieces[pieces.length - 1] = "=20";
            } else if ("\t".equals(last)) {
                pieces[pieces.length - 1] = "=09";
            }
        }
        int left = 0;
        for (int i = 0; i < pieces.length; i++) {
            left += pieces[i].length();
        }
        int used = 0;
        for (int i = 0; i < pieces.length; i++) {
            // What is left may finish the line; otherwise leave room for the "=".
            if (used + left > LINE && used + pieces[i].length() > LINE - 1) {
                out.append('=').append(CRLF);
                used = 0;
            }
            out.append(pieces[i]);
            used += pieces[i].length();
            left -= pieces[i].length();
        }
    }
}
