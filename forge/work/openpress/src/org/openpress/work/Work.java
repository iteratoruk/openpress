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

import java.util.ArrayList;
import java.util.List;

/**
 * A piece of scholarship: one paper, from the day it arrives, with
 * its revisions and what has happened to it (note WORK-1).
 */
public class Work {

    private int workNo;
    private String handle;
    private String state;
    private List revisions = new ArrayList();
    private List history = new ArrayList();

    /** Its number, by which the tables are joined. */
    public int getWorkNo() {
        return workNo;
    }

    public void setWorkNo(int workNo) {
        this.workNo = workNo;
    }

    /** The name it is known by: PREFIX/NUMBER. */
    public String getHandle() {
        return handle;
    }

    public void setHandle(String handle) {
        this.handle = handle;
    }

    /** Where it has got to. */
    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    /** Its revisions, each a Revision, the first first. */
    public List getRevisions() {
        return revisions;
    }

    /** What has happened to it, each a WorkEvent, in order. */
    public List getHistory() {
        return history;
    }

    /** The state of a work when it has just arrived. */
    public static final String SUBMITTED = "submitted";

    // The states the editors' decisions put it in (DECISION-1, 5.5).
    public static final String ACCEPTED = "accepted";
    public static final String AWAITING_REVISION = "awaiting revision";
    public static final String REJECTED = "rejected";

    /** Sent again in answer to a decision (REVISE-1, 5.1). */
    public static final String REVISED = "revised";

    /** Its proof passed for press by its author (PRESS-1, 5.5). */
    public static final String PASSED = "passed for press";

    /** Published as an article (PUBLISH-1, 4.4). */
    public static final String PUBLISHED = "published";
    public static final String WITHDRAWN = "withdrawn";
}
