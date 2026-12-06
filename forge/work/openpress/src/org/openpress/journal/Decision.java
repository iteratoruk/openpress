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
import java.util.List;

/**
 * An editor's decision on a revision of a work: an assertion of the
 * kind "decision" with the word that was decided (note DECISION-1,
 * 2).  Its words are the text of the assertion.  Its reports are the
 * texts, and nothing else, of the reviews that go to the author with
 * it (7.3).
 */
public class Decision {

    public static final String ACCEPT = "accept";
    public static final String REVISE = "revise";
    public static final String REJECT = "reject";

    private int assertionNo;
    private String decision;
    private int workNo;
    private int revisionNo;
    private int personNo;
    private String signedAs;
    private Timestamp assertedAt;
    private String words;
    private List reports;
    private int decided;
    private Integer lastRequestNo;

    public int getAssertionNo() {
        return assertionNo;
    }

    public void setAssertionNo(int assertionNo) {
        this.assertionNo = assertionNo;
    }

    public String getDecision() {
        return decision;
    }

    public void setDecision(String decision) {
        this.decision = decision;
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

    public String getWords() {
        return words;
    }

    public void setWords(String words) {
        this.words = words;
    }

    public List getReports() {
        return reports;
    }

    public void setReports(List reports) {
        this.reports = reports;
    }

    /** A count of decisions, where one was asked for. */
    public int getDecided() {
        return decided;
    }

    public void setDecided(int decided) {
        this.decided = decided;
    }

    /**
     * The number of the last request for a review there was when
     * this was decided, up to which it closes the requests of its
     * work (6.1); null where there was none.
     */
    public Integer getLastRequestNo() {
        return lastRequestNo;
    }

    public void setLastRequestNo(Integer lastRequestNo) {
        this.lastRequestNo = lastRequestNo;
    }
}
