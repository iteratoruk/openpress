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

import java.util.List;

/**
 * The answer to a search: one page of the matches, and how many
 * there are in all (note doc/search.txt, SEARCH-1, 5).
 */
public class Found {

    private int total;
    private int page;
    private int pages;
    private List matches;

    public Found(int total, int page, int pages, List matches) {
        this.total = total;
        this.page = page;
        this.pages = pages;
        this.matches = matches;
    }

    /** How many pages of the index match. */
    public int getTotal() {
        return total;
    }

    /** Which page of the matches this is, from 1. */
    public int getPage() {
        return page;
    }

    /** How many pages of matches there are. */
    public int getPages() {
        return pages;
    }

    /** The matches of this page, each a Match, the best first. */
    public List getMatches() {
        return matches;
    }
}
