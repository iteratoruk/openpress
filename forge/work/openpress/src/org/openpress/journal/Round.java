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
 * The record of one round of a work, as a reviewer of a later round
 * is shown it (note ROUND-1, 2 and 5.1): the reports its decision
 * showed the author, and the reply that answered the decision.  It
 * has neither who wrote the reports nor the editors' words.
 */
public class Round {

    private int number;
    private int revisionNo;
    private List reports;
    private String reply;
    private Timestamp repliedAt;
    private int revisedAs;

    /** Which round of the work it is, the first being 1. */
    public int getNumber() {
        return number;
    }

    public void setNumber(int number) {
        this.number = number;
    }

    /** The revision that was decided on, which the reports are about. */
    public int getRevisionNo() {
        return revisionNo;
    }

    public void setRevisionNo(int revisionNo) {
        this.revisionNo = revisionNo;
    }

    /** The reports, each a String, in the order the author saw them. */
    public List getReports() {
        return reports;
    }

    public void setReports(List reports) {
        this.reports = reports;
    }

    /** The author's reply to its decision; null if there is none yet. */
    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

    public Timestamp getRepliedAt() {
        return repliedAt;
    }

    public void setRepliedAt(Timestamp repliedAt) {
        this.repliedAt = repliedAt;
    }

    /** The revision that came with the reply; 0 if there is none yet. */
    public int getRevisedAs() {
        return revisedAs;
    }

    public void setRevisedAs(int revisedAs) {
        this.revisedAs = revisedAs;
    }
}
