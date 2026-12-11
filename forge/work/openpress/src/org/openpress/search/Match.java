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

/**
 * One page of the index that has the words asked for (note
 * doc/search.txt, SEARCH-1, 5.2).
 */
public class Match {

    private String path;
    private String title;
    private String excerptHtml;

    public Match(String path, String title, String excerptHtml) {
        this.path = path;
        this.title = title;
        this.excerptHtml = excerptHtml;
    }

    /** The address of the page without the name of the machine. */
    public String getPath() {
        return path;
    }

    /** The title of the page, as text. */
    public String getTitle() {
        return title;
    }

    /**
     * The excerpt as HTML: escaped, with each of the words found in
     * it between &lt;strong&gt; and &lt;/strong&gt;, and no other
     * markup (5.4).
     */
    public String getExcerptHtml() {
        return excerptHtml;
    }
}
