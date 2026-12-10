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
 * The retraction of an article: a notice signed by one of the
 * editors of the work, for the editors of its journal, and published
 * beside the article (note RETRACT-1).
 */
public class Retraction {

    private int assertionNo;
    private int workNo;
    private int revisionNo;
    private int personNo;
    private String signedAs;
    private Timestamp assertedAt;
    private String words;

    /** The number of the assertion that is the retraction. */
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

    /** The revision that was published, and is retracted. */
    public int getRevisionNo() {
        return revisionNo;
    }

    public void setRevisionNo(int revisionNo) {
        this.revisionNo = revisionNo;
    }

    /** The editor who signed it. */
    public int getPersonNo() {
        return personNo;
    }

    public void setPersonNo(int personNo) {
        this.personNo = personNo;
    }

    /** The name under which it was signed. */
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

    /** The notice; null where it was not read. */
    public String getWords() {
        return words;
    }

    public void setWords(String words) {
        this.words = words;
    }
}
