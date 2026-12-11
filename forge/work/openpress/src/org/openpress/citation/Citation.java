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

import java.sql.Timestamp;

/**
 * That one published article cites another work held here (note
 * doc/citation-3.txt, CITE-3, 4).
 */
public class Citation {

    private int citingWorkNo;
    private int citedWorkNo;
    private Timestamp publishedAt;

    /** The work of the article that cites. */
    public int getCitingWorkNo() {
        return citingWorkNo;
    }

    public void setCitingWorkNo(int citingWorkNo) {
        this.citingWorkNo = citingWorkNo;
    }

    /** The work that is cited. */
    public int getCitedWorkNo() {
        return citedWorkNo;
    }

    public void setCitedWorkNo(int citedWorkNo) {
        this.citedWorkNo = citedWorkNo;
    }

    /** When the article that cites was published. */
    public Timestamp getPublishedAt() {
        return publishedAt;
    }

    public void setPublishedAt(Timestamp publishedAt) {
        this.publishedAt = publishedAt;
    }
}
