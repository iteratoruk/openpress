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

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * A work as its authors gave it on one occasion.  Once stored it is
 * never changed.
 */
public class Revision {

    private int workNo;
    private int revisionNo;
    private Timestamp storedAt;
    private String title;
    private String abstractText;
    private List byline = new ArrayList();
    private List files = new ArrayList();

    public int getWorkNo() {
        return workNo;
    }

    public void setWorkNo(int workNo) {
        this.workNo = workNo;
    }

    /** 1 for the first. */
    public int getRevisionNo() {
        return revisionNo;
    }

    public void setRevisionNo(int revisionNo) {
        this.revisionNo = revisionNo;
    }

    /** When it was stored, by the clock of the database. */
    public Timestamp getStoredAt() {
        return storedAt;
    }

    public void setStoredAt(Timestamp storedAt) {
        this.storedAt = storedAt;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    /** The abstract; null if none was given. */
    public String getAbstract() {
        return abstractText;
    }

    public void setAbstract(String abstractText) {
        this.abstractText = abstractText;
    }

    /** The authors as they wrote themselves, each a BylineEntry, in order. */
    public List getByline() {
        return byline;
    }

    /** Its files, each a RevisionFile, in order of name. */
    public List getFiles() {
        return files;
    }
}
