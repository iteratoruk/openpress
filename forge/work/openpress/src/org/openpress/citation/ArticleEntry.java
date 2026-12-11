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

import java.util.List;

import org.openpress.journal.Article;

/**
 * The entry by which an article is cited, as BibTeX reads it (note
 * doc/citation.txt, CITE-1, 3).
 */
public class ArticleEntry {

    private ArticleEntry() {
    }

    /** The entry of an article, whole. */
    public static String of(Article article) {
        String handle = Tex.of(article.getHandle());
        StringBuffer entry = new StringBuffer();
        // The key is the handle (3.1).
        entry.append("@article{").append(article.getHandle()).append(",\n");
        field(entry, "author", authors(article.getNames()), false);
        // As its authors wrote it, capitals and all (3.4).
        field(entry, "title", "{" + Tex.of(article.getTitle()) + "}", false);
        field(entry, "journal", Tex.of(article.getJournalTitle()), false);
        field(entry, "volume", String.valueOf(article.getVolume()), false);
        field(entry, "number", String.valueOf(article.getArticle()), false);
        field(entry, "year", String.valueOf(article.getYear()), false);
        field(entry, "note", (article.isRetracted() ? "Retracted.  " : "")
                             + "Handle " + handle, false);
        field(entry, "handle", handle, true);
        return entry.append("}\n").toString();
    }

    /** One field on its line, the names in a column (3.2). */
    private static void field(StringBuffer entry, String name, String text,
                              boolean last) {
        entry.append("  ").append(name);
        for (int i = name.length(); i < 7; i++) {
            entry.append(' ');
        }
        entry.append(" = {").append(text).append(last ? "}\n" : "},\n");
    }

    /** The names of the byline as BibTeX takes names (3.2, 3.3). */
    private static String authors(List names) {
        StringBuffer authors = new StringBuffer();
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            if (i > 0) {
                authors.append(" and ");
            }
            // BibTeX would take a comma for the end of a surname and
            // the word "and" for the end of a name.
            String small = " " + name.toLowerCase() + " ";
            if (name.indexOf(',') >= 0 || small.indexOf(" and ") >= 0) {
                authors.append('{').append(Tex.of(name)).append('}');
            } else {
                authors.append(Tex.of(name));
            }
        }
        return authors.toString();
    }
}
