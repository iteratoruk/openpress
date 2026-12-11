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
