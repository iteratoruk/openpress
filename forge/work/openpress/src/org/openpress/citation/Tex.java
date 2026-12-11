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
package org.openpress.citation;

/**
 * Plain text written as TeX reads it (note doc/citation.txt, CITE-1,
 * 4).
 */
public class Tex {

    /**
     * How the characters 160 to 255 of ISO 8859-1 are written (4.3);
     * null for one that is left as it is.
     */
    private static final String[] LATIN_1 = {
        "~", "!`", null, "\\pounds{}", null, null, null, "\\S{}",
        null, "\\copyright{}", null, null, null, null, null, null,
        null, null, null, null, null, null, "\\P{}", null,
        null, null, null, null, null, null, null, "?`",
        "{\\`A}", "{\\'A}", "{\\^A}", "{\\~A}", "{\\\"A}", "{\\AA}",
        "{\\AE}", "{\\c{C}}",
        "{\\`E}", "{\\'E}", "{\\^E}", "{\\\"E}", "{\\`I}", "{\\'I}",
        "{\\^I}", "{\\\"I}",
        null, "{\\~N}", "{\\`O}", "{\\'O}", "{\\^O}", "{\\~O}",
        "{\\\"O}", "$\\times$",
        "{\\O}", "{\\`U}", "{\\'U}", "{\\^U}", "{\\\"U}", "{\\'Y}",
        null, "{\\ss}",
        "{\\`a}", "{\\'a}", "{\\^a}", "{\\~a}", "{\\\"a}", "{\\aa}",
        "{\\ae}", "{\\c{c}}",
        "{\\`e}", "{\\'e}", "{\\^e}", "{\\\"e}", "{\\`\\i}", "{\\'\\i}",
        "{\\^\\i}", "{\\\"\\i}",
        null, "{\\~n}", "{\\`o}", "{\\'o}", "{\\^o}", "{\\~o}",
        "{\\\"o}", "$\\div$",
        "{\\o}", "{\\`u}", "{\\'u}", "{\\^u}", "{\\\"u}", "{\\'y}",
        null, "{\\\"y}"
    };

    /**
     * The commands that are letters and signs, each with what it
     * prints (CITE-2, 4.2, 4.3).
     */
    private static final String[] SIGNS = {
        "ss", "\u00df", "ae", "\u00e6", "AE", "\u00c6", "oe", "\u0153",
        "OE", "\u0152", "o", "\u00f8", "O", "\u00d8", "aa", "\u00e5",
        "AA", "\u00c5", "l", "\u0142", "L", "\u0141", "i", "i", "j", "j",
        "pounds", "\u00a3", "S", "\u00a7", "P", "\u00b6",
        "copyright", "\u00a9", "dag", "\u2020", "times", "\u00d7",
        "div", "\u00f7", "$", "$", "&", "&", "#", "#", "_", "_", "%", "%",
        "{", "{", "}", "}", "textbackslash", "\\", "textless", "<",
        "textgreater", ">", "textbar", "|", "textbraceleft", "{",
        "textbraceright", "}", " ", " ", ",", " ", "\\", " ", "-", "",
        "/", ""
    };

    /**
     * The accents, each with the letters it goes on and those
     * letters accented (CITE-2, 4.1).
     */
    private static final String[] ACCENTS = {
        "`", "AEIOUaeiou",
        "\u00c0\u00c8\u00cc\u00d2\u00d9\u00e0\u00e8\u00ec\u00f2\u00f9",
        "'", "AEIOUYaeiouy",
        "\u00c1\u00c9\u00cd\u00d3\u00da\u00dd\u00e1\u00e9\u00ed\u00f3"
        + "\u00fa\u00fd",
        "^", "AEIOUaeiou",
        "\u00c2\u00ca\u00ce\u00d4\u00db\u00e2\u00ea\u00ee\u00f4\u00fb",
        "\"", "AEIOUaeiouy",
        "\u00c4\u00cb\u00cf\u00d6\u00dc\u00e4\u00eb\u00ef\u00f6\u00fc"
        + "\u00ff",
        "~", "ANOano", "\u00c3\u00d1\u00d5\u00e3\u00f1\u00f5",
        "c", "Cc", "\u00c7\u00e7"
    };

    private Tex() {
    }

    /** The text, so written that TeX prints what was typed. */
    public static String of(String text) {
        StringBuffer tex = new StringBuffer();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            String written = written(c);
            if (written == null) {
                tex.append(c);
            } else {
                tex.append(written);
            }
        }
        return tex.toString();
    }

    /**
     * The plain text of a text that is TeX, as nearly as a reader
     * would see it printed (CITE-2, 4).
     */
    public static String plain(String tex) {
        StringBuffer plain = new StringBuffer();
        int length = tex.length();
        int at = 0;
        while (at < length) {
            char c = tex.charAt(at);
            if (c == '\\') {
                if (++at >= length) {
                    break;
                }
                // A command: letters, or one other character.
                int began = at;
                if (isLetter(tex.charAt(at))) {
                    while (at < length && isLetter(tex.charAt(at))) {
                        at++;
                    }
                } else {
                    at++;
                }
                String name = tex.substring(began, at);
                if (isLetter(name.charAt(0))) {
                    at = afterSpaces(tex, at);
                }
                int accent = found(ACCENTS, 3, name);
                if (accent >= 0) {
                    // What the accent goes on: a group, a command
                    // such as \i, or one character (4.1).
                    at = afterSpaces(tex, at);
                    int end = at;
                    if (at < length && tex.charAt(at) == '{') {
                        end = closing(tex, at);
                    } else if (at < length && tex.charAt(at) == '\\') {
                        end = at + 1;
                        while (end < length && isLetter(tex.charAt(end))) {
                            end++;
                        }
                    } else if (at < length) {
                        end = at + 1;
                    }
                    String on = plain(tex.substring(at, end));
                    at = end;
                    if (on.length() == 0) {
                        // \~{} and \^{} are the signs themselves (4.2).
                        if ("~".equals(name) || "^".equals(name)) {
                            plain.append(name);
                        }
                    } else {
                        int letter = ACCENTS[accent + 1].indexOf(on.charAt(0));
                        plain.append(letter < 0 ? on.charAt(0)
                                     : ACCENTS[accent + 2].charAt(letter));
                        plain.append(on.substring(1));
                    }
                } else {
                    int sign = found(SIGNS, 2, name);
                    if (sign >= 0) {
                        plain.append(SIGNS[sign + 1]);
                    }
                    // The name of any other command is dropped (4.4).
                }
            } else if (c == '{' || c == '}' || c == '$') {
                at++;
            } else if (c == '~') {
                plain.append(' ');
                at++;
            } else if (tex.startsWith("---", at)) {
                plain.append('\u2014');
                at += 3;
            } else if (tex.startsWith("--", at)) {
                plain.append('\u2013');
                at += 2;
            } else if (tex.startsWith("``", at)) {
                plain.append('\u201c');
                at += 2;
            } else if (tex.startsWith("''", at)) {
                plain.append('\u201d');
                at += 2;
            } else if (tex.startsWith("!`", at)) {
                plain.append('\u00a1');
                at += 2;
            } else if (tex.startsWith("?`", at)) {
                plain.append('\u00bf');
                at += 2;
            } else {
                plain.append(c);
                at++;
            }
        }
        return plain.toString();
    }

    private static boolean isLetter(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
    }

    private static int afterSpaces(String tex, int at) {
        while (at < tex.length() && tex.charAt(at) == ' ') {
            at++;
        }
        return at;
    }

    /** Past the brace that closes the one at a place, or the end. */
    private static int closing(String tex, int at) {
        int depth = 0;
        for (int i = at; i < tex.length(); i++) {
            if (tex.charAt(i) == '{') {
                depth++;
            } else if (tex.charAt(i) == '}' && --depth == 0) {
                return i + 1;
            }
        }
        return tex.length();
    }

    /** Where a name stands in a table of so many columns, or -1. */
    private static int found(String[] table, int columns, String name) {
        for (int i = 0; i < table.length; i += columns) {
            if (table[i].equals(name)) {
                return i;
            }
        }
        return -1;
    }

    /** How one character is written, or null for as it is. */
    private static String written(char c) {
        switch (c) {
        // What TeX keeps for itself (4.1).
        case '$': return "\\$";
        case '&': return "\\&";
        case '#': return "\\#";
        case '_': return "\\_";
        case '%': return "\\%";
        case '~': return "\\~{}";
        case '^': return "\\^{}";
        case '\\': return "\\textbackslash{}";
        case '<': return "\\textless{}";
        case '>': return "\\textgreater{}";
        case '|': return "\\textbar{}";
        // BibTeX counts these even after a backslash (4.2).
        case '{': return "\\textbraceleft{}";
        case '}': return "\\textbraceright{}";
        // 4.5
        case '\t': return " ";
        case '\n': return " ";
        case '\r': return " ";
        // 4.4
        case '\u2013': return "--";
        case '\u2014': return "---";
        case '\u2018': return "`";
        case '\u2019': return "'";
        case '\u201c': return "``";
        case '\u201d': return "''";
        default:
            return c >= 160 && c <= 255 ? LATIN_1[c - 160] : null;
        }
    }
}
