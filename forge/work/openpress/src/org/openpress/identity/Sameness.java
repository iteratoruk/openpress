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
 * A statement that two records are one person (note
 * doc/identity-3.txt, IDENT-3, 3.1).  The ground is how it came to
 * be stated; nobody made a statement of the press.  The names and
 * handles are those of the two records themselves.
 */
public class Sameness {

    private int statementNo;
    private int oneNo;
    private int otherNo;
    private String ground;
    private Integer claimNo;
    private Integer madeBy;
    private Timestamp madeAt;
    private String oneName;
    private String oneHandle;
    private String otherName;
    private String otherHandle;
    private String madeByName;

    public int getStatementNo() {
        return statementNo;
    }

    public void setStatementNo(int statementNo) {
        this.statementNo = statementNo;
    }

    public int getOneNo() {
        return oneNo;
    }

    public void setOneNo(int oneNo) {
        this.oneNo = oneNo;
    }

    public int getOtherNo() {
        return otherNo;
    }

    public void setOtherNo(int otherNo) {
        this.otherNo = otherNo;
    }

    public String getGround() {
        return ground;
    }

    public void setGround(String ground) {
        this.ground = ground;
    }

    public Integer getClaimNo() {
        return claimNo;
    }

    public void setClaimNo(Integer claimNo) {
        this.claimNo = claimNo;
    }

    public Integer getMadeBy() {
        return madeBy;
    }

    public void setMadeBy(Integer madeBy) {
        this.madeBy = madeBy;
    }

    public Timestamp getMadeAt() {
        return madeAt;
    }

    public void setMadeAt(Timestamp madeAt) {
        this.madeAt = madeAt;
    }

    public String getOneName() {
        return oneName;
    }

    public void setOneName(String oneName) {
        this.oneName = oneName;
    }

    public String getOneHandle() {
        return oneHandle;
    }

    public void setOneHandle(String oneHandle) {
        this.oneHandle = oneHandle;
    }

    public String getOtherName() {
        return otherName;
    }

    public void setOtherName(String otherName) {
        this.otherName = otherName;
    }

    public String getOtherHandle() {
        return otherHandle;
    }

    public void setOtherHandle(String otherHandle) {
        this.otherHandle = otherHandle;
    }

    public String getMadeByName() {
        return madeByName;
    }

    public void setMadeByName(String madeByName) {
        this.madeByName = madeByName;
    }
}
