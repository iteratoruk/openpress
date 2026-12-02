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
package org.openpress.work;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * What an author hands in, of which a revision is made: a title, an
 * abstract, the authors and the files.
 */
public class Manuscript {

    private String title;
    private String abstractText;
    private List authors = new ArrayList();
    private List names = new ArrayList();
    private List files = new ArrayList();

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAbstract() {
        return abstractText;
    }

    public void setAbstract(String abstractText) {
        this.abstractText = abstractText;
    }

    /** Adds an author, after those added already. */
    public void addAuthor(String name, String affiliation) {
        BylineEntry entry = new BylineEntry();
        entry.setPlace(authors.size() + 1);
        entry.setName(name);
        entry.setAffiliation(affiliation);
        authors.add(entry);
    }

    /**
     * Adds a file.
     *
     * @param name what the author calls it: paper.tex, figures/one.eps
     * @param file where its contents are now
     */
    public void addFile(String name, File file) {
        names.add(name);
        files.add(file);
    }

    /** The authors, each a BylineEntry with no work or revision yet. */
    List authors() {
        return authors;
    }

    int files() {
        return files.size();
    }

    String name(int i) {
        return (String) names.get(i);
    }

    File file(int i) {
        return (File) files.get(i);
    }
}
