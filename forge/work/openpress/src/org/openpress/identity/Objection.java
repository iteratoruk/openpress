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
package org.openpress.identity;

import java.sql.Timestamp;

/**
 * That the person an identification names said it is not them, and
 * how an editor answered (note IDENT-2, 5).  The outcome is null
 * until an editor has answered.
 */
public class Objection {

    private int objectionNo;
    private int identificationNo;
    private int personNo;
    private String words;
    private Timestamp madeAt;
    private String personName;
    private String outcome;
    private String reason;
    private int answeredBy;

    public int getObjectionNo() {
        return objectionNo;
    }

    public void setObjectionNo(int objectionNo) {
        this.objectionNo = objectionNo;
    }

    public int getIdentificationNo() {
        return identificationNo;
    }

    public void setIdentificationNo(int identificationNo) {
        this.identificationNo = identificationNo;
    }

    public int getPersonNo() {
        return personNo;
    }

    public void setPersonNo(int personNo) {
        this.personNo = personNo;
    }

    public String getWords() {
        return words;
    }

    public void setWords(String words) {
        this.words = words;
    }

    public Timestamp getMadeAt() {
        return madeAt;
    }

    public void setMadeAt(Timestamp madeAt) {
        this.madeAt = madeAt;
    }

    public String getPersonName() {
        return personName;
    }

    public void setPersonName(String personName) {
        this.personName = personName;
    }

    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        this.outcome = outcome;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public int getAnsweredBy() {
        return answeredBy;
    }

    public void setAnsweredBy(int answeredBy) {
        this.answeredBy = answeredBy;
    }
}
