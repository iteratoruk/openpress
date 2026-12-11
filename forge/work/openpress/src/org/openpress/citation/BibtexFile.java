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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A BibTeX file as read (note doc/citation-2.txt, CITE-2, 3).
 */
public class BibtexFile {

    /** The months, as the standard styles know them (2). */
    private static final String[] MONTHS = {
        "jan", "January", "feb", "February", "mar", "March",
        "apr", "April", "may", "May", "jun", "June", "jul", "July",
        "aug", "August", "sep", "September", "oct", "October",
        "nov", "November", "dec", "December"
    };

    /** What cannot stand in a name, with the space and its like. */
    private static final String NOT_IN_A_NAME = "\"#%'(),={}";

    /** A fault of the file: what cannot be read (3.7). */
    private static class Fault extends Exception {
        Fault(String message) {
            super(message);
        }
    }

    private List entries = new ArrayList();
    private List faults = new ArrayList();
    private Map byKey = new HashMap();
    private Map abbreviations = new HashMap();
    private String text;
    private int at;

    private BibtexFile(String text) {
        this.text = text;
        for (int i = 0; i < MONTHS.length; i += 2) {
            abbreviations.put(MONTHS[i], MONTHS[i + 1]);
        }
    }

    /** Reads a file; whatever it holds, this does not fail (3.7). */
    public static BibtexFile read(String text) {
        BibtexFile file = new BibtexFile(text == null ? "" : text);
        file.read();
        return file;
    }

    /** Its entries, each a BibtexEntry, in order. */
    public List getEntries() {
        return entries;
    }

    /** The entry of a key, capitals disregarded, or null. */
    public BibtexEntry entry(String key) {
        return (BibtexEntry) byKey.get(key.toLowerCase());
    }

    /** What could not be read, each "line N: ...", in order. */
    public List getFaults() {
        return faults;
    }

    private void read() {
        while (true) {
            int began = text.indexOf('@', at);
            if (began < 0) {
                return;
            }
            at = began + 1;
            try {
                entry();
            } catch (Fault fault) {
                faults.add("line " + line(began) + ": "
                           + fault.getMessage());
                // On at the next line that begins with "@" (3.7).
                int next = text.indexOf("\n@", began);
                at = next < 0 ? text.length() : next + 1;
            }
        }
    }

    /** What follows an "@": an entry, or nothing to do with one. */
    private void entry() throws Fault {
        spaces();
        String kind = name().toLowerCase();
        spaces();
        if (kind.length() == 0 || at >= text.length()
                || text.charAt(at) != '{' && text.charAt(at) != '(') {
            return;
        }
        char close = text.charAt(at) == '{' ? '}' : ')';
        if ("comment".equals(kind)) {
            comment(close);
        } else if ("preamble".equals(kind)) {
            at++;
            text();
            closed(close);
        } else if ("string".equals(kind)) {
            at++;
            spaces();
            String name = name().toLowerCase();
            if (name.length() == 0) {
                throw new Fault("the name of an abbreviation was expected");
            }
            equalsSign();
            String stood = text();
            closed(close);
            abbreviations.put(name, stood);
        } else {
            at++;
            reference(kind, close);
        }
    }

    /** A comment, to the brace or parenthesis that answers its first. */
    private void comment(char close) throws Fault {
        int depth = 0;
        for (; at < text.length(); at++) {
            char c = text.charAt(at);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
            }
            if (c == close && depth <= 0) {
                at++;
                return;
            }
        }
        throw new Fault("a comment that never ends");
    }

    /** An entry proper, from its key (3.3). */
    private void reference(String kind, char close) throws Fault {
        spaces();
        int began = at;
        while (at < text.length() && text.charAt(at) != ','
               && text.charAt(at) != close && !isSpace(text.charAt(at))) {
            at++;
        }
        if (at == began) {
            throw new Fault("the key of an entry was expected");
        }
        BibtexEntry entry = new BibtexEntry(kind, text.substring(began, at));
        while (true) {
            spaces();
            if (at < text.length() && text.charAt(at) == close) {
                break;
            }
            if (at >= text.length() || text.charAt(at) != ',') {
                throw new Fault("a comma or the end of the entry "
                                + entry.getKey() + " was expected");
            }
            at++;
            spaces();
            if (at < text.length() && text.charAt(at) == close) {
                break;
            }
            String name = name().toLowerCase();
            if (name.length() == 0) {
                throw new Fault("the name of a field of " + entry.getKey()
                                + " was expected");
            }
            equalsSign();
            entry.put(name, text());
        }
        at++;
        // Of two with one key the first is kept (3.6).
        String key = entry.getKey().toLowerCase();
        if (!byKey.containsKey(key)) {
            byKey.put(key, entry);
            entries.add(entry);
        }
    }

    /** A text: pieces joined by "#" (3.4), its spaces as 3.5 has them. */
    private String text() throws Fault {
        StringBuffer whole = new StringBuffer();
        while (true) {
            spaces();
            whole.append(piece());
            spaces();
            if (at >= text.length() || text.charAt(at) != '#') {
                break;
            }
            at++;
        }
        StringBuffer spaced = new StringBuffer();
        boolean space = false;
        for (int i = 0; i < whole.length(); i++) {
            char c = whole.charAt(i);
            if (isSpace(c)) {
                space = true;
            } else {
                if (space && spaced.length() > 0) {
                    spaced.append(' ');
                }
                space = false;
                spaced.append(c);
            }
        }
        return spaced.toString();
    }

    private String piece() throws Fault {
        if (at >= text.length()) {
            throw new Fault("a text was expected and the file ended");
        }
        char c = text.charAt(at);
        int began = at + 1;
        if (c == '{') {
            int depth = 0;
            for (; at < text.length(); at++) {
                if (text.charAt(at) == '{') {
                    depth++;
                } else if (text.charAt(at) == '}' && --depth == 0) {
                    return text.substring(began, at++);
                }
            }
            throw new Fault("a brace that is never closed");
        }
        if (c == '"') {
            int depth = 0;
            for (at++; at < text.length(); at++) {
                char d = text.charAt(at);
                if (d == '{') {
                    depth++;
                } else if (d == '}' && --depth < 0) {
                    throw new Fault("a closing brace too many");
                } else if (d == '"' && depth == 0) {
                    return text.substring(began, at++);
                }
            }
            throw new Fault("a quotation mark that is never closed");
        }
        if (c >= '0' && c <= '9') {
            while (at < text.length() && text.charAt(at) >= '0'
                   && text.charAt(at) <= '9') {
                at++;
            }
            return text.substring(began - 1, at);
        }
        int line = line(at);
        String name = name().toLowerCase();
        if (name.length() == 0) {
            throw new Fault("a text was expected");
        }
        String stood = (String) abbreviations.get(name);
        if (stood == null) {
            // It stands for nothing, and that is noted (3.7).
            faults.add("line " + line + ": the abbreviation " + name
                       + " was never made");
            return "";
        }
        return stood;
    }

    /** A name: of a kind, a field or an abbreviation. */
    private String name() {
        int began = at;
        while (at < text.length() && !isSpace(text.charAt(at))
               && NOT_IN_A_NAME.indexOf(text.charAt(at)) < 0) {
            at++;
        }
        return text.substring(began, at);
    }

    private void equalsSign() throws Fault {
        spaces();
        if (at >= text.length() || text.charAt(at) != '=') {
            throw new Fault("an equals sign was expected");
        }
        at++;
    }

    private void closed(char close) throws Fault {
        spaces();
        if (at >= text.length() || text.charAt(at) != close) {
            throw new Fault("\"" + close + "\" was expected");
        }
        at++;
    }

    private void spaces() {
        while (at < text.length() && isSpace(text.charAt(at))) {
            at++;
        }
    }

    private static boolean isSpace(char c) {
        return c <= ' ';
    }

    /** The number of the line a place of the file is in, from 1. */
    private int line(int place) {
        int line = 1;
        for (int i = 0; i < place; i++) {
            if (text.charAt(i) == '\n') {
                line++;
            }
        }
        return line;
    }
}
