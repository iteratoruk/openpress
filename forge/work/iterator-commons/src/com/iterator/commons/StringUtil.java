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
package com.iterator.commons;

import java.util.ArrayList;
import java.util.List;

/**
 * Operations on strings that java.lang.String does not provide.
 */
public class StringUtil {

    private StringUtil() {
    }

    /**
     * Cuts a string into the pieces that lie between occurrences of a
     * separator character.
     */
    public static String[] split(String text, char separator) {
        List pieces = new ArrayList();
        int start = 0;
        int end = text.indexOf(separator);
        while (end >= 0) {
            pieces.add(text.substring(start, end));
            start = end + 1;
            end = text.indexOf(separator, start);
        }
        pieces.add(text.substring(start));
        return (String[]) pieces.toArray(new String[pieces.size()]);
    }

    /**
     * Sets a text again in lines no longer than a width, as for a
     * letter: its words, which are whatever stands between white
     * space, are put one space apart on as few lines as will hold
     * them.  A word longer than the width has a line to itself.
     * Paragraphs, which are parted by one or more empty lines, are
     * kept apart by one.  Lines are parted by "\n" and the last has
     * none.
     */
    public static String fold(String text, int width) {
        StringBuffer folded = new StringBuffer();
        int column = 0;      // how much of the line in hand is written
        int breaks = 0;      // line ends met since the last word
        int at = 0;
        while (at < text.length()) {
            char c = text.charAt(at);
            if (c == '\n') {
                breaks++;
            }
            if (c <= ' ') {
                at++;
                continue;
            }
            int end = at;
            while (end < text.length() && text.charAt(end) > ' ') {
                end++;
            }
            if (folded.length() == 0) {
                // The first word: nothing goes before it.
            } else if (breaks > 1) {
                folded.append("\n\n");
                column = 0;
            } else if (column + 1 + (end - at) > width) {
                folded.append('\n');
                column = 0;
            } else {
                folded.append(' ');
                column++;
            }
            folded.append(text.substring(at, end));
            column += end - at;
            breaks = 0;
            at = end;
        }
        return folded.toString();
    }
}
