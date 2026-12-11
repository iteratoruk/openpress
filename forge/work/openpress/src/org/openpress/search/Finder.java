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
package org.openpress.search;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

import com.iterator.commons.html.Html;

/**
 * Asks the search engine: runs htsearch as a program, with the query
 * as its one argument, and reads the lines that Open Press's
 * templates make it print (note doc/search.txt, SEARCH-1, 6).
 */
public class Finder {

    /** What every page of the site ends its title with (5.2). */
    private static final String SITE = " - Open Press";

    /** Between these htsearch puts each word found (6.2). */
    private static final String BEGIN = "{{{";
    private static final String END = "}}}";

    /** What htsearch puts where an excerpt is cut from its page. */
    private static final String CUT = "...";

    private static final String HEX = "0123456789ABCDEF";

    private String command;
    private String[] arguments;
    private int secondsToWait;

    /**
     * @param command the program and what arguments it is to have
     *        before the query, parted by spaces:
     *        "/usr/lib/cgi-bin/htsearch"
     * @param secondsToWait how long the program is given (6.4)
     */
    public Finder(String command, int secondsToWait) {
        this.command = command;
        StringTokenizer parts = new StringTokenizer(command);
        arguments = new String[parts.countTokens() + 1];
        for (int i = 0; parts.hasMoreTokens(); i++) {
            arguments[i] = parts.nextToken();
        }
        this.secondsToWait = secondsToWait;
    }

    /**
     * The pages that have all the words (4.3), ten at a time.
     *
     * @param page which ten, from 1
     * @exception SearchException if the search engine does not
     *            answer or cannot be understood (5.5)
     */
    public Found find(String words, int page) {
        return read(printed(query(words, page)));
    }

    /**
     * The query as htsearch takes it (6.1): everything but the
     * letters and digits of ASCII written as for an address, in ISO
     * 8859-1, and what is beyond that as a space (4.4).
     */
    public static String query(String words, int page) {
        StringBuffer query = new StringBuffer("words=");
        for (int i = 0; i < words.length(); i++) {
            char c = words.charAt(i);
            if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'
                    || c >= '0' && c <= '9') {
                query.append(c);
            } else {
                int written = c > 255 ? ' ' : c;
                query.append('%').append(HEX.charAt(written >> 4))
                     .append(HEX.charAt(written & 15));
            }
        }
        return query.append("&page=").append(page < 1 ? 1 : page).toString();
    }

    /** Runs the program on a query; the lines it printed. */
    private List printed(String query) {
        String[] run = (String[]) arguments.clone();
        run[run.length - 1] = query;
        final Process process;
        try {
            process = Runtime.getRuntime().exec(run);
        } catch (IOException e) {
            throw new SearchException(command + " cannot be run: "
                                      + e.getMessage());
        }
        // Somebody to stop it when it has had its time (6.4).
        final boolean[] stopped = new boolean[1];
        final long allowed = secondsToWait * 1000L;
        Thread watcher = new Thread() {
            public void run() {
                try {
                    Thread.sleep(allowed);
                } catch (InterruptedException e) {
                    return;
                }
                stopped[0] = true;
                process.destroy();
            }
        };
        watcher.start();
        List lines = new ArrayList();
        try {
            process.getOutputStream().close();
            BufferedReader from = new BufferedReader(new InputStreamReader(
                    process.getInputStream(), "ISO8859_1"));
            for (String line = from.readLine(); line != null;
                    line = from.readLine()) {
                lines.add(line);
            }
            from.close();
            process.getErrorStream().close();
            process.waitFor();
        } catch (IOException e) {
            if (!stopped[0]) {
                throw new SearchException(command + " could not be read: "
                                          + e.getMessage());
            }
        } catch (InterruptedException e) {
            throw new SearchException(command + " was not waited for");
        } finally {
            watcher.interrupt();
        }
        if (stopped[0]) {
            throw new SearchException(command + " was given " + secondsToWait
                                      + " seconds and was stopped");
        }
        return lines;
    }

    /** Makes the answer of the lines (6.2). */
    private Found read(List lines) {
        int total = -1;
        int page = 1;
        int pages = 1;
        boolean ended = false;
        List matches = new ArrayList();
        for (int i = 0; i < lines.size() && !ended; i++) {
            String line = (String) lines.get(i);
            if (line.startsWith("matches ")) {
                total = number(line, lines);
            } else if (line.startsWith("page ")) {
                page = number(line, lines);
            } else if (line.startsWith("pages ")) {
                pages = number(line, lines);
            } else if (line.startsWith("match ") && total >= 0) {
                matches.add(match(line, lines));
            } else if ("end".equals(line) && total >= 0) {
                ended = true;
            }
            // Anything else is passed over.
        }
        if (!ended) {
            throw notUnderstood(lines);
        }
        return new Found(total, page, pages, matches);
    }

    private int number(String line, List lines) {
        try {
            return Integer.parseInt(line.substring(line.indexOf(' ')).trim());
        } catch (NumberFormatException e) {
            throw notUnderstood(lines);
        }
    }

    private Match match(String line, List lines) {
        StringTokenizer parts = new StringTokenizer(line, " ");
        if (parts.countTokens() < 3) {
            throw notUnderstood(lines);
        }
        parts.nextToken();
        String address = decoded(parts.nextToken());
        String title = text(decoded(parts.nextToken()));
        String excerpt = parts.hasMoreTokens()
                         ? text(whole(decoded(parts.nextToken()))).trim()
                         : "";
        // The address without the name of the machine (5.2).
        int host = address.indexOf("://");
        if (host < 0) {
            throw notUnderstood(lines);
        }
        int path = address.indexOf('/', host + 3);
        if (title.endsWith(SITE) && title.length() > SITE.length()) {
            title = title.substring(0, title.length() - SITE.length());
        }
        return new Match(path < 0 ? "/" : address.substring(path), title,
                         marked(excerpt));
    }

    private SearchException notUnderstood(List lines) {
        StringBuffer said = new StringBuffer();
        for (int i = 0; i < lines.size() && said.length() < 300; i++) {
            said.append(lines.get(i)).append(' ');
        }
        return new SearchException(command + " did not answer so as to be"
                + " understood: " + said.toString().trim());
    }

    /** What was written as for an address: %E9 is the character 233. */
    private static String decoded(String written) {
        StringBuffer text = new StringBuffer();
        for (int i = 0; i < written.length(); i++) {
            char c = written.charAt(i);
            if (c == '%' && i + 2 < written.length()
                    && HEX.indexOf(Character.toUpperCase(
                               written.charAt(i + 1))) >= 0
                    && HEX.indexOf(Character.toUpperCase(
                               written.charAt(i + 2))) >= 0) {
                text.append((char) (16 * HEX.indexOf(Character.toUpperCase(
                                             written.charAt(i + 1)))
                                    + HEX.indexOf(Character.toUpperCase(
                                             written.charAt(i + 2)))));
                i += 2;
            } else {
                text.append(c);
            }
        }
        return text.toString();
    }

    /**
     * The excerpt without the piece of a reference that htsearch,
     * cutting by characters, left at its beginning or its end:
     * "...;quot; calls" and "said &amp;quo..." (6.3).
     */
    private static String whole(String excerpt) {
        String whole = excerpt;
        if (whole.startsWith(CUT)) {
            String rest = whole.substring(CUT.length());
            // At most "amp;" and then "quot;".
            for (int piece = 0; piece < 2; piece++) {
                int end = 0;
                while (end < rest.length() && end < 4
                       && rest.charAt(end) >= 'a' && rest.charAt(end) <= 'z') {
                    end++;
                }
                if (end < rest.length() && rest.charAt(end) == ';') {
                    rest = rest.substring(end + 1);
                }
            }
            whole = CUT + rest;
        }
        if (whole.endsWith(CUT)) {
            String rest = whole.substring(0, whole.length() - CUT.length());
            int begin = rest.lastIndexOf('&');
            boolean broken = begin >= 0 && rest.length() - begin <= 9;
            for (int i = begin + 1; broken && i < rest.length(); i++) {
                char c = rest.charAt(i);
                broken = c >= 'a' && c <= 'z' || c == ';';
            }
            // A whole reference ends with its semicolon.
            if (broken && !rest.endsWith(";")) {
                rest = rest.substring(0, begin);
            }
            whole = rest + CUT;
        }
        return whole;
    }

    /**
     * The references ht://Dig keeps and htsearch adds turned back
     * into their characters, until none is left (6.3).
     */
    private static String text(String kept) {
        String text = kept;
        for (int pass = 0; pass < 4; pass++) {
            String before = text;
            text = replaced(text, "&lt;", "<");
            text = replaced(text, "&gt;", ">");
            text = replaced(text, "&quot;", "\"");
            text = replaced(text, "&amp;", "&");
            if (text.equals(before)) {
                break;
            }
        }
        return text;
    }

    private static String replaced(String text, String from, String to) {
        int at = text.indexOf(from);
        if (at < 0) {
            return text;
        }
        StringBuffer out = new StringBuffer();
        int done = 0;
        while (at >= 0) {
            out.append(text.substring(done, at)).append(to);
            done = at + from.length();
            at = text.indexOf(from, done);
        }
        return out.append(text.substring(done)).toString();
    }

    /** The excerpt escaped, each word found made strong (5.2, 5.4). */
    private static String marked(String excerpt) {
        StringBuffer html = new StringBuffer();
        int done = 0;
        while (true) {
            int begin = excerpt.indexOf(BEGIN, done);
            int end = begin < 0 ? -1
                      : excerpt.indexOf(END, begin + BEGIN.length());
            if (end < 0) {
                Html.escape(excerpt.substring(done), html);
                return html.toString();
            }
            Html.escape(excerpt.substring(done, begin), html);
            html.append("<strong>");
            Html.escape(excerpt.substring(begin + BEGIN.length(), end), html);
            html.append("</strong>");
            done = end + END.length();
        }
    }
}
