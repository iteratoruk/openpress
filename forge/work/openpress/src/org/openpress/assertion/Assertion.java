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
package org.openpress.assertion;

import java.sql.Timestamp;

/**
 * A statement signed by a person about a revision of a work (note
 * REVIEW-2, 2): what kind it is, who made it and as whom, when, and
 * its text.
 */
public class Assertion {

    /** The kind of a review (note REVIEW-2). */
    public static final String REVIEW = "review";

    /** The kind of an editor's decision (note DECISION-1). */
    public static final String DECISION = "decision";

    /** The kind of an author's reply (note REVISE-1). */
    public static final String REPLY = "reply";

    /** The kind of an author's passing for press (note PRESS-1). */
    public static final String PASSING = "passing";

    /** The kind of a correction of an article (note CORRECT-1). */
    public static final String CORRECTION = "correction";

    /** The kind of a withdrawal of a paper (note WITHDRAW-1). */
    public static final String WITHDRAWAL = "withdrawal";

    /** The kind of a retraction of an article (note RETRACT-1). */
    public static final String RETRACTION = "retraction";

    private int assertionNo;
    private String kind;
    private int workNo;
    private int revisionNo;
    private int personNo;
    private String signedAs;
    private Timestamp assertedAt;
    private String body;

    public int getAssertionNo() {
        return assertionNo;
    }

    public void setAssertionNo(int assertionNo) {
        this.assertionNo = assertionNo;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public int getWorkNo() {
        return workNo;
    }

    public void setWorkNo(int workNo) {
        this.workNo = workNo;
    }

    public int getRevisionNo() {
        return revisionNo;
    }

    public void setRevisionNo(int revisionNo) {
        this.revisionNo = revisionNo;
    }

    public int getPersonNo() {
        return personNo;
    }

    public void setPersonNo(int personNo) {
        this.personNo = personNo;
    }

    public String getSignedAs() {
        return signedAs;
    }

    public void setSignedAs(String signedAs) {
        this.signedAs = signedAs;
    }

    public Timestamp getAssertedAt() {
        return assertedAt;
    }

    public void setAssertedAt(Timestamp assertedAt) {
        this.assertedAt = assertedAt;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }
}
