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
package org.openpress.typeset;

import java.sql.Timestamp;

/**
 * One attempt to make a PDF of one revision of a work, as it is
 * recorded (note TYPESET-1, 6.2).
 */
public class Typesetting {

    /** It made a proof. */
    public static final String TYPESET = "typeset";

    /** It did not, and says why. */
    public static final String FAILED = "failed";

    private int typesettingNo;
    private int workNo;
    private int revisionNo;
    private String outcome;
    private String reason;
    private String proof;
    private Integer pages;
    private Timestamp typesetAt;

    public int getTypesettingNo() {
        return typesettingNo;
    }

    public void setTypesettingNo(int typesettingNo) {
        this.typesettingNo = typesettingNo;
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

    /** TYPESET or FAILED. */
    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        this.outcome = outcome;
    }

    /** Why it failed, in one sentence; null if it did not. */
    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    /** The name of the PDF made; null if none was. */
    public String getProof() {
        return proof;
    }

    public void setProof(String proof) {
        this.proof = proof;
    }

    /** The proof's number of pages; null if there is no proof. */
    public Integer getPages() {
        return pages;
    }

    public void setPages(Integer pages) {
        this.pages = pages;
    }

    /** When it was recorded. */
    public Timestamp getTypesetAt() {
        return typesetAt;
    }

    public void setTypesetAt(Timestamp typesetAt) {
        this.typesetAt = typesetAt;
    }
}
