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
 * A correction of an article (note CORRECT-1): an assertion of the
 * kind "correction", whose text says what in the article is wrong
 * and what is to be read in its place, and what the editors made of
 * it.
 */
public class Correction {

    /** The standing of a correction that awaits its answer. */
    public static final String PROPOSED = "proposed";

    /** The outcome, and then the standing, of one put beside its article. */
    public static final String PUBLISHED = "published";

    /** The outcome, and then the standing, of one the editors refused. */
    public static final String DECLINED = "declined";

    private int assertionNo;
    private int workNo;
    private int revisionNo;
    private int personNo;
    private String signedAs;
    private Timestamp assertedAt;
    private String words;
    private String outcome;
    private Integer number;
    private String reason;
    private Integer answeredBy;
    private String answeredAs;
    private Timestamp answeredAt;
    private boolean fromEditor;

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

    /** The revision that was published, which it corrects. */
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

    /** The name of whoever signed it, as it was then. */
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

    /** The correction itself; null unless it was read. */
    public String getWords() {
        return words;
    }

    public void setWords(String words) {
        this.words = words;
    }

    /** PUBLISHED or DECLINED; null until it is answered. */
    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        this.outcome = outcome;
    }

    /**
     * Its place among the published corrections of its article, from 1;
     * null unless it is published.
     */
    public Integer getNumber() {
        return number;
    }

    public void setNumber(Integer number) {
        this.number = number;
    }

    /** The editor's words to its author; null unless it was declined. */
    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    /** The editor who answered; null until then. */
    public Integer getAnsweredBy() {
        return answeredBy;
    }

    public void setAnsweredBy(Integer answeredBy) {
        this.answeredBy = answeredBy;
    }

    /** That editor's name. */
    public String getAnsweredAs() {
        return answeredAs;
    }

    public void setAnsweredAs(String answeredAs) {
        this.answeredAs = answeredAs;
    }

    public Timestamp getAnsweredAt() {
        return answeredAt;
    }

    public void setAnsweredAt(Timestamp answeredAt) {
        this.answeredAt = answeredAt;
    }

    /**
     * Whether an editor of the journal signed it, and not the author
     * of the article (3.1).
     */
    public boolean isFromEditor() {
        return fromEditor;
    }

    public void setFromEditor(boolean fromEditor) {
        this.fromEditor = fromEditor;
    }

    /** PROPOSED, PUBLISHED or DECLINED (2). */
    public String getStanding() {
        return outcome == null ? PROPOSED : outcome;
    }
}
