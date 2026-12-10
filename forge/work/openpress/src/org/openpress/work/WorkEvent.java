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

/**
 * Something that happened to a work.
 */
public class WorkEvent {

    private int sequence;
    private int workNo;
    private String event;
    private String state;
    private Timestamp happenedAt;

    /**
     * Who made it happen; null where nobody did, and for what was
     * stored before change 5 (SUBMIT-1, 7).
     */
    private Integer personNo;

    public int getSequence() {
        return sequence;
    }

    public void setSequence(int sequence) {
        this.sequence = sequence;
    }

    public int getWorkNo() {
        return workNo;
    }

    public void setWorkNo(int workNo) {
        this.workNo = workNo;
    }

    /** What happened. */
    public String getEvent() {
        return event;
    }

    public void setEvent(String event) {
        this.event = event;
    }

    /** The state the work was in afterwards. */
    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    /** When, by the clock of the database. */
    public Integer getPersonNo() {
        return personNo;
    }

    public void setPersonNo(Integer personNo) {
        this.personNo = personNo;
    }

    public Timestamp getHappenedAt() {
        return happenedAt;
    }

    public void setHappenedAt(Timestamp happenedAt) {
        this.happenedAt = happenedAt;
    }

    /** A work was first stored. */
    public static final String SUBMITTED = "submitted";

    /** A further revision of it was stored. */
    public static final String REVISED = "revised";

    // The editors' decisions (DECISION-1, 5.5).
    public static final String ACCEPTED = "accepted";
    public static final String REVISION_ASKED = "revision asked";
    public static final String REJECTED = "rejected";

    /** Its author passed its proof for press (PRESS-1, 5.5). */
    public static final String PASSED = "passed for press";

    /** An editor published it as an article (PUBLISH-1, 4.4). */
    public static final String PUBLISHED = "published";

    /** A correction was published beside it (CORRECT-1, 4.4). */
    public static final String CORRECTED = "corrected";

    /** Its author took it back, or an editor let it go (WITHDRAW-1). */
    public static final String WITHDRAWN = "withdrawn";

    /** Its editors retracted the article (RETRACT-1, 3.5). */
    public static final String RETRACTED = "retracted";

    /** The press stopped sending its text (WITHHOLD-1, 3.3). */
    public static final String WITHHELD = "withheld";
}
