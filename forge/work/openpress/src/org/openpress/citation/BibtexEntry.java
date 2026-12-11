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
 * One reference as BibTeX reads it: a kind, a key and fields (notes
 * doc/citation.txt, CITE-1, and doc/citation-2.txt, CITE-2, 3).
 */
public class BibtexEntry {

    private String kind;
    private String key;
    private List names = new ArrayList();
    private Map texts = new HashMap();

    public BibtexEntry(String kind, String key) {
        this.kind = kind;
        this.key = key;
    }

    /** "book", "article": in small letters. */
    public String getKind() {
        return kind;
    }

    /** As written. */
    public String getKey() {
        return key;
    }

    /** The names of its fields, in small letters, in order. */
    public List getNames() {
        return names;
    }

    /** The text of a field, which is TeX, or null if it has none. */
    public String get(String name) {
        return (String) texts.get(name);
    }

    /** Gives it a field, unless it has one of that name (3.6). */
    public void put(String name, String text) {
        if (!texts.containsKey(name)) {
            names.add(name);
            texts.put(name, text);
        }
    }

    /** The entry as it is written in a file (3.8). */
    public String written() {
        int longest = 0;
        for (int i = 0; i < names.size(); i++) {
            longest = Math.max(longest, ((String) names.get(i)).length());
        }
        StringBuffer written = new StringBuffer();
        written.append('@').append(kind).append('{').append(key);
        written.append(",\n");
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            written.append("  ").append(name);
            for (int j = name.length(); j < longest; j++) {
                written.append(' ');
            }
            written.append(" = {").append(texts.get(name));
            written.append(i == names.size() - 1 ? "}\n" : "},\n");
        }
        return written.append("}\n").toString();
    }
}
