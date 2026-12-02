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
package com.iterator.commons.html;

/**
 * What is done to text on its way into a page of HTML.  The rule is
 * in the note doc/html.txt.
 */
public class Html {

    private Html() {
    }

    /**
     * Escapes a text: writes it so that a browser shows every
     * character of it and obeys none.  What is written is ASCII.
     *
     * @param out the text being built, to the end of which the
     *        escaped text is added
     */
    public static void escape(String text, StringBuffer out) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
            case '&': out.append("&amp;"); break;
            case '<': out.append("&lt;"); break;
            case '>': out.append("&gt;"); break;
            case '"': out.append("&quot;"); break;
            case '\'': out.append("&#39;"); break;
            default:
                if (c >= 160) {
                    out.append("&#").append((int) c).append(';');
                } else if ((c >= ' ' && c <= '~') || c == '\t'
                           || c == '\n' || c == '\r') {
                    out.append(c);
                }
                // Any other is a control character, and is left out.
            }
        }
    }
}
