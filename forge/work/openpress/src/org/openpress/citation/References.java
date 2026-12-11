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
import java.util.StringTokenizer;

import com.iterator.commons.html.Html;

/**
 * The references of a paper: which of the entries of its BibTeX
 * files it cites, and how they are shown (note doc/citation-2.txt,
 * CITE-2, 5 and 6).
 */
public class References {

    /** The "others" of BibTeX: more names than are given. */
    private static final String OTHERS = "others";

    /** Where a reference was published, after the book it is in (6.1). */
    private static final String[] PUBLISHED = {
        "school", "institution", "organization", "publisher", "address",
        "howpublished"
    };

    private References() {
    }

    /**
     * The names of the BibTeX files a paper was typeset with,
     * without their ending, from the file ".aux" that LaTeX wrote
     * (5.1).
     */
    public static List bibdata(String aux) {
        return listed(aux, "\\bibdata{");
    }

    /**
     * The entries a paper cites, written as a file (5.2, 5.3): those
     * of the keys the ".aux" file cites, in the order of first
     * citation, from the texts of its BibTeX files in their order.
     * Empty when it cites none of them.
     */
    public static String cited(String aux, List texts) {
        List files = new ArrayList();
        for (int i = 0; i < texts.size(); i++) {
            files.add(BibtexFile.read((String) texts.get(i)));
        }
        List cited = new ArrayList();
        Map taken = new HashMap();
        List keys = listed(aux, "\\citation{");
        for (int i = 0; i < keys.size(); i++) {
            String key = (String) keys.get(i);
            for (int j = 0; j < files.size(); j++) {
                BibtexFile file = (BibtexFile) files.get(j);
                if ("*".equals(key)) {
                    // Every entry of the files, in their order (5.1).
                    for (int k = 0; k < file.getEntries().size(); k++) {
                        take((BibtexEntry) file.getEntries().get(k), cited,
                             taken);
                    }
                } else if (file.entry(key) != null) {
                    take(file.entry(key), cited, taken);
                    break;
                }
            }
        }
        StringBuffer written = new StringBuffer();
        for (int i = 0; i < cited.size(); i++) {
            if (i > 0) {
                written.append('\n');
            }
            written.append(((BibtexEntry) cited.get(i)).written());
        }
        return written.toString();
    }

    /** Each entry is a reference once, the first of a key (3.6). */
    private static void take(BibtexEntry entry, List cited, Map taken) {
        String key = entry.getKey().toLowerCase();
        if (!taken.containsKey(key)) {
            taken.put(key, entry);
            cited.add(entry);
        }
    }

    /**
     * What is listed, parted by commas, between the braces of every
     * use of a command in an ".aux" file, in order.
     */
    private static List listed(String aux, String command) {
        List listed = new ArrayList();
        int at = aux.indexOf(command);
        while (at >= 0) {
            int end = aux.indexOf('}', at);
            if (end < 0) {
                break;
            }
            StringTokenizer parts = new StringTokenizer(
                    aux.substring(at + command.length(), end), ",");
            while (parts.hasMoreTokens()) {
                String part = parts.nextToken().trim();
                if (part.length() > 0) {
                    listed.add(part);
                }
            }
            at = aux.indexOf(command, end);
        }
        return listed;
    }

    /**
     * What could not be read of BibTeX files, each "NAME.bib, line N:
     * ...", from their names without ending and their texts.
     */
    public static List faults(List names, List texts) {
        List faults = new ArrayList();
        for (int i = 0; i < texts.size(); i++) {
            List found = BibtexFile.read((String) texts.get(i)).getFaults();
            for (int j = 0; j < found.size(); j++) {
                faults.add(names.get(i) + ".bib, " + found.get(j));
            }
        }
        return faults;
    }

    /** The references a file of them holds, each a Reference (6.1). */
    public static List read(String references) {
        List entries = BibtexFile.read(references).getEntries();
        List read = new ArrayList();
        for (int i = 0; i < entries.size(); i++) {
            BibtexEntry entry = (BibtexEntry) entries.get(i);
            read.add(new Reference(entry, html(entry)));
        }
        return read;
    }

    /** A reference in words (6.1). */
    private static String html(BibtexEntry entry) {
        List parts = new ArrayList();
        List authors = names(entry.get("author"));
        List editors = names(entry.get("editor"));
        if (authors.size() > 0) {
            parts.add(escaped(together(authors)));
        } else if (editors.size() > 0) {
            parts.add(escaped(together(editors)
                              + (editors.size() > 1 ? " (eds.)" : " (ed.)")));
        }
        String title = plain(entry, "title");
        if (title.length() > 0) {
            parts.add("<cite>" + escaped(title) + "</cite>");
        }
        String volume = plain(entry, "volume");
        if ("article".equals(entry.getKind())) {
            add(parts, plain(entry, "journal"));
            String number = plain(entry, "number");
            if (volume.length() > 0 && number.length() > 0) {
                add(parts, volume + "(" + number + ")");
            } else if (number.length() > 0) {
                add(parts, "no. " + number);
            } else {
                add(parts, volume);
            }
        } else {
            String book = plain(entry, "booktitle");
            if (book.length() > 0) {
                add(parts, "in " + book);
            }
            if (authors.size() > 0 && editors.size() > 0) {
                add(parts, "ed. " + together(editors));
            }
            if (volume.length() > 0) {
                add(parts, "vol. " + volume);
            }
        }
        String pages = plain(entry, "pages");
        if (pages.length() > 0) {
            boolean several = pages.indexOf('-') >= 0
                    || pages.indexOf('\u2013') >= 0
                    || pages.indexOf(',') >= 0;
            add(parts, (several ? "pp. " : "p. ") + pages);
        }
        add(parts, plain(entry, "series"));
        String edition = plain(entry, "edition");
        if (edition.length() > 0) {
            add(parts, edition + " edition");
        }
        for (int i = 0; i < PUBLISHED.length; i++) {
            add(parts, plain(entry, PUBLISHED[i]));
        }
        add(parts, (plain(entry, "month") + " "
                    + plain(entry, "year")).trim());
        StringBuffer html = new StringBuffer();
        for (int i = 0; i < parts.size(); i++) {
            html.append(i > 0 ? ", " : "").append(parts.get(i));
        }
        if (html.length() == 0) {
            html.append(escaped(entry.getKey()));
        }
        html.append('.');
        String note = plain(entry, "note");
        if (note.length() > 0) {
            html.append(' ').append(escaped(note));
            if (!note.endsWith(".")) {
                html.append('.');
            }
        }
        return html.toString();
    }

    private static void add(List parts, String text) {
        if (text.length() > 0) {
            parts.add(escaped(text));
        }
    }

    private static String escaped(String text) {
        StringBuffer escaped = new StringBuffer();
        Html.escape(text, escaped);
        return escaped.toString();
    }

    /** The text of a field out of TeX; empty if there is none. */
    private static String plain(BibtexEntry entry, String name) {
        String text = entry.get(name);
        return text == null ? "" : Tex.plain(text).trim();
    }

    /**
     * The names of a field of names, as BibTeX parts them: by the
     * word "and" outside braces.  "Surname, Forenames" is turned
     * about, and "others" is the last if it is there.
     */
    private static List names(String field) {
        List names = new ArrayList();
        if (field == null) {
            return names;
        }
        int depth = 0;
        int began = 0;
        for (int i = 0; i <= field.length(); i++) {
            char c = i < field.length() ? field.charAt(i) : ' ';
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
            }
            boolean parted = depth == 0
                    && field.regionMatches(true, i, " and ", 0, 5);
            if (parted || i == field.length()) {
                String name = field.substring(began, i).trim();
                int comma = commaOutsideBraces(name);
                if (comma >= 0) {
                    name = name.substring(comma + 1).trim() + " "
                           + name.substring(0, comma).trim();
                }
                name = Tex.plain(name).trim();
                if (name.length() > 0) {
                    names.add(name);
                }
                began = i + 5;
                i += parted ? 4 : 0;
            }
        }
        return names;
    }

    private static int commaOutsideBraces(String name) {
        int depth = 0;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
            } else if (c == ',' && depth == 0) {
                return i;
            }
        }
        return -1;
    }

    /** "A", "A and B", "A, B and C"; "A, B and others". */
    private static String together(List names) {
        StringBuffer together = new StringBuffer();
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) {
                together.append(i == names.size() - 1 ? " and " : ", ");
            }
            together.append(names.get(i));
        }
        return together.toString();
    }
}
