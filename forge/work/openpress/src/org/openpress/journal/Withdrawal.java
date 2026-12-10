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
package org.openpress.journal;

import java.sql.Timestamp;

/**
 * The withdrawal of a paper by its author (note WITHDRAW-1): an
 * assertion of the kind "withdrawal", and whether it has taken
 * effect.
 */
public class Withdrawal {

    /**
     * The effect of one signed before the proof was passed for press,
     * and the standing of any that has taken effect.
     */
    public static final String WITHDRAWN = "withdrawn";

    /**
     * The effect of one signed after, and its standing until an
     * editor releases the paper.
     */
    public static final String ASKED = "asked";

    private int assertionNo;
    private int workNo;
    private int revisionNo;
    private int personNo;
    private String signedAs;
    private Timestamp assertedAt;
    private String words;
    private String effect;
    private Integer releasedBy;
    private String releasedAs;
    private Timestamp releasedAt;

    /** The number of its assertion. */
    public int getAssertionNo() {
        return assertionNo;
    }

    public void setAssertionNo(int assertionNo) {
        this.assertionNo = assertionNo;
    }

    public int getWorkNo() {
        return workNo;
    }

    public void setWorkNo(int workNo) {
        this.workNo = workNo;
    }

    /** The latest revision of the work when it was signed. */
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

    /** The name of the author, as it was then. */
    public String getSignedAs() {
        return signedAs;
    }

    public void setSignedAs(String signedAs) {
        this.signedAs = signedAs;
    }

    /** When it was signed. */
    public Timestamp getAssertedAt() {
        return assertedAt;
    }

    public void setAssertedAt(Timestamp assertedAt) {
        this.assertedAt = assertedAt;
    }

    /** What the author wrote to the editors; null unless it was read. */
    public String getWords() {
        return words;
    }

    public void setWords(String words) {
        this.words = words;
    }

    /**
     * WITHDRAWN if it took effect as it was signed, ASKED if it was put
     * to the editors.
     */
    public String getEffect() {
        return effect;
    }

    public void setEffect(String effect) {
        this.effect = effect;
    }

    /** The editor who released the paper; null if none has. */
    public Integer getReleasedBy() {
        return releasedBy;
    }

    public void setReleasedBy(Integer releasedBy) {
        this.releasedBy = releasedBy;
    }

    /** That editor's name. */
    public String getReleasedAs() {
        return releasedAs;
    }

    public void setReleasedAs(String releasedAs) {
        this.releasedAs = releasedAs;
    }

    public Timestamp getReleasedAt() {
        return releasedAt;
    }

    public void setReleasedAt(Timestamp releasedAt) {
        this.releasedAt = releasedAt;
    }

    /** WITHDRAWN once it has taken effect; until then ASKED (2). */
    public String getStanding() {
        return WITHDRAWN.equals(effect) || releasedBy != null
               ? WITHDRAWN : ASKED;
    }
}
