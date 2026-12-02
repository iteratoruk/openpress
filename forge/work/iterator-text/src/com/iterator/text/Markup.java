/*
 * iterator-text: editorial text, typed plainly, made into HTML.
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
package com.iterator.text;

import java.util.ArrayList;
import java.util.List;

/**
 * Makes HTML of editorial text typed plainly, as one types a letter:
 * a blank line between paragraphs, a heading underlined, a star
 * before each point of a list, *stars* round a word that matters.
 *
 * <pre>
 *     String html = new Markup().toHtml(journal.getAims());
 * </pre>
 *
 * <p>The result is a piece of HTML in ASCII to be put inside a page.
 * HTML typed into the text is shown, never obeyed, and no text is a
 * mistake.  The note doc/text.txt has the whole of it.  This may be
 * used by many threads at once.
 */
public class Markup {

    private static final String[] SCHEMES = {
        "http://", "https://", "ftp://", "mailto:"
    };

    /** What may end an address but belongs to the sentence. */
    private static final String SENTENCE = ".,;:!?')";

    /** What an address cannot run past, besides a blank. */
    private static final String ENDS_ADDRESS = "<>\"[]";

    private int level;

    /** Headings begin at H2. */
    public Markup() {
        this(2);
    }

    /**
     * @param level the level of heading for a line underlined with
     *        "="; one underlined with "-" has the next
     * @exception IllegalArgumentException if it is not from 1 to 5
     */
    public Markup(int level) {
        if (level < 1 || level > 5) {
            throw new IllegalArgumentException("headings begin at a level"
                    + " from 1 to 5, not " + level);
        }
        this.level = level;
    }

    /**
     * Renders a text.
     *
     * @param text what was typed; null is no text
     * @return the HTML, each block ending its line; "" for no text
     */
    public String toHtml(String text) {
        StringBuffer out = new StringBuffer();
        if (text != null) {
            blocks(lines(text), out);
        }
        return out.toString();
    }

    /** The lines of a text, without their ends or blanks at the end. */
    private static List lines(String text) {
        List lines = new ArrayList();
        int from = 0;
        for (int at = 0; at <= text.length(); at++) {
            char c = at < text.length() ? text.charAt(at) : '\n';
            if (c == '\n' || c == '\r') {
                int end = at;
                while (end > from
                        && Character.isWhitespace(text.charAt(end - 1))) {
                    end--;
                }
                lines.add(text.substring(from, end));
                if (c == '\r' && at + 1 < text.length()
                        && text.charAt(at + 1) == '\n') {
                    at++;
                }
                from = at + 1;
            }
        }
        return lines;
    }

    // Blocks

    private void blocks(List lines, StringBuffer out) {
        int at = 0;
        while (at < lines.size()) {
            if (line(lines, at).length() == 0) {
                at++;
            } else {
                at = block(lines, at, endOfBlock(lines, at), out);
            }
        }
    }

    private static String line(List lines, int at) {
        return (String) lines.get(at);
    }

    private static int endOfBlock(List lines, int from) {
        int end = from;
        while (end < lines.size() && line(lines, end).length() > 0) {
            end++;
        }
        return end;
    }

    /**
     * Renders the block that begins at a line, or as much of it as
     * is one thing.
     *
     * @return the line to go on from
     */
    private int block(List lines, int from, int end, StringBuffer out) {
        String first = line(lines, from);
        if (first.charAt(0) == '>') {
            quotation(lines, from, end, out);
            return end;
        }
        if (Character.isWhitespace(first.charAt(0))) {
            return asTyped(lines, from, end, out);
        }
        if (row(first, '-')) {
            out.append("<hr>\n");
            return from + 1;
        }
        if (point(first) >= 0 || numbered(first) >= 0) {
            list(lines, from, end, out);
            return end;
        }
        if (from + 1 < end) {
            String under = line(lines, from + 1);
            if (row(under, '=') || row(under, '-')) {
                int h = row(under, '=') ? level : level + 1;
                out.append("<h").append(h).append('>');
                inline(first, true, out);
                out.append("</h").append(h).append(">\n");
                return from + 2;
            }
        }
        StringBuffer paragraph = new StringBuffer(first);
        for (int i = from + 1; i < end; i++) {
            paragraph.append('\n').append(line(lines, i).trim());
        }
        out.append("<p>");
        inline(paragraph.toString(), true, out);
        out.append("</p>\n");
        return end;
    }

    /** Whether a line is made only of three or more of a mark. */
    private static boolean row(String line, char mark) {
        for (int i = 0; i < line.length(); i++) {
            if (line.charAt(i) != mark) {
                return false;
            }
        }
        return line.length() >= 3;
    }

    /** Where the words of a point begin; -1 if the line is no point. */
    private static int point(String line) {
        boolean is = line.length() > 2 && line.charAt(1) == ' '
                && (line.charAt(0) == '*' || line.charAt(0) == '-');
        return is ? 2 : -1;
    }

    /** The same for a numbered point. */
    private static int numbered(String line) {
        int digits = 0;
        while (digits < line.length()
                && Character.isDigit(line.charAt(digits))) {
            digits++;
        }
        boolean is = digits >= 1 && digits <= 3
                && line.length() > digits + 2
                && line.charAt(digits) == '.'
                && line.charAt(digits + 1) == ' ';
        return is ? digits + 2 : -1;
    }

    private void list(List lines, int from, int end, StringBuffer out) {
        boolean counted = numbered(line(lines, from)) >= 0;
        out.append(counted ? "<ol>\n" : "<ul>\n");
        StringBuffer words = null;
        for (int i = from; i <= end; i++) {
            String line = i < end ? line(lines, i) : null;
            int start = line == null ? 0
                    : counted ? numbered(line) : point(line);
            if (start < 0) {
                words.append('\n').append(line.trim());
                continue;
            }
            if (words != null) {
                out.append("<li>");
                inline(words.toString(), true, out);
                out.append("</li>\n");
            }
            if (line != null) {
                words = new StringBuffer(line.substring(start).trim());
            }
        }
        out.append(counted ? "</ol>\n" : "</ul>\n");
    }

    private void quotation(List lines, int from, int end, StringBuffer out) {
        List quoted = new ArrayList();
        for (int i = from; i < end; i++) {
            String line = line(lines, i);
            if (line.startsWith("> ")) {
                line = line.substring(2);
            } else if (line.startsWith(">")) {
                line = line.substring(1);
            }
            quoted.add(line);
        }
        out.append("<blockquote>\n");
        blocks(quoted, out);
        out.append("</blockquote>\n");
    }

    /** @return the line after the text set as typed */
    private int asTyped(List lines, int from, int end, StringBuffer out) {
        // Blocks of the kind that follow are one with this.
        for (int next = end; next < lines.size(); next++) {
            String line = line(lines, next);
            if (line.length() > 0) {
                if (!Character.isWhitespace(line.charAt(0))) {
                    break;
                }
                end = endOfBlock(lines, next);
                next = end - 1;
            }
        }
        int shared = Integer.MAX_VALUE;
        for (int i = from; i < end; i++) {
            String line = line(lines, i);
            int blanks = 0;
            while (blanks < line.length()
                    && Character.isWhitespace(line.charAt(blanks))) {
                blanks++;
            }
            if (line.length() > 0 && blanks < shared) {
                shared = blanks;
            }
        }
        out.append("<pre>");
        for (int i = from; i < end; i++) {
            String line = line(lines, i);
            if (i > from) {
                out.append('\n');
            }
            if (line.length() > 0) {
                escape(line.substring(shared), out);
            }
        }
        out.append("</pre>\n");
        return end;
    }

    // Within a block

    /**
     * Renders the wording of a paragraph, heading or point.
     *
     * @param links whether addresses in it are to be made links
     */
    private void inline(String text, boolean links, StringBuffer out) {
        int at = 0;
        while (at < text.length()) {
            char c = text.charAt(at);
            int after = -1;
            if (c == '[' && links) {
                after = bracketed(text, at, out);
            } else if (c == '*' || c == '_') {
                after = emphasis(text, at, links, out);
            } else if (links && !letterBefore(text, at)) {
                after = address(text, at, out);
            }
            if (after < 0) {
                escape(text.substring(at, at + 1), out);
                after = at + 1;
            }
            at = after;
        }
    }

    private static boolean letterBefore(String text, int at) {
        return at > 0 && Character.isLetterOrDigit(text.charAt(at - 1));
    }

    /**
     * Each of the three that follow renders what begins at a place,
     * if it is what they look for, and returns the place after it;
     * if it is not, they render nothing and return -1.
     */
    private int emphasis(String text, int at, boolean links,
                         StringBuffer out) {
        char mark = text.charAt(at);
        if (letterBefore(text, at) || at + 1 == text.length()
                || Character.isWhitespace(text.charAt(at + 1))
                || text.charAt(at + 1) == mark) {
            return -1;
        }
        for (int close = at + 2; close < text.length(); close++) {
            if (text.charAt(close) == mark
                    && !Character.isWhitespace(text.charAt(close - 1))
                    && (close + 1 == text.length() || !Character
                        .isLetterOrDigit(text.charAt(close + 1)))) {
                String tag = mark == '*' ? "strong" : "em";
                out.append('<').append(tag).append('>');
                inline(text.substring(at + 1, close), links, out);
                out.append("</").append(tag).append('>');
                return close + 1;
            }
        }
        return -1;
    }

    private int address(String text, int at, StringBuffer out) {
        int scheme = scheme(text, at);
        if (scheme == 0) {
            return -1;
        }
        int end = at + scheme;
        while (end < text.length()
                && !Character.isWhitespace(text.charAt(end))
                && ENDS_ADDRESS.indexOf(text.charAt(end)) < 0) {
            end++;
        }
        while (end > at + scheme
                && SENTENCE.indexOf(text.charAt(end - 1)) >= 0) {
            end--;
        }
        if (end == at + scheme) {
            return -1;
        }
        String address = text.substring(at, end);
        link(address, address, out);
        return end;
    }

    private int bracketed(String text, int at, StringBuffer out) {
        int close = text.indexOf(']', at);
        if (close < 0) {
            return -1;
        }
        String within = text.substring(at + 1, close);
        int end = 0;
        while (end < within.length()
                && !Character.isWhitespace(within.charAt(end))) {
            end++;
        }
        String address = within.substring(0, end);
        int scheme = scheme(address, 0);
        if (scheme == 0 || scheme == address.length()) {
            return -1;
        }
        String words = within.substring(end).trim();
        link(address, words.length() == 0 ? address : words, out);
        return close + 1;
    }

    /** The length of the scheme an address begins with; 0 if none. */
    private static int scheme(String text, int at) {
        for (int i = 0; i < SCHEMES.length; i++) {
            if (text.regionMatches(true, at, SCHEMES[i], 0,
                                   SCHEMES[i].length())) {
                return SCHEMES[i].length();
            }
        }
        return 0;
    }

    private void link(String address, String words, StringBuffer out) {
        out.append("<a href=\"");
        escape(address, out);
        out.append("\">");
        inline(words, false, out);
        out.append("</a>");
    }

    private static void escape(String text, StringBuffer out) {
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
                           || c == '\n') {
                    out.append(c);
                }
                // Any other is a control character, and is left out.
            }
        }
    }
}
