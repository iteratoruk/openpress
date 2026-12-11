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

import org.openpress.typeset.Typesetting;
import org.openpress.work.Work;

/**
 * One paper as the editors' list of its journal gives it to one
 * reader: with whom it lies and what is owed (note
 * doc/editors-2.txt, EDITOR-2, 3).
 */
public class Listing {

    /** With whom a paper lies (3.1). */
    public static final String WITH_EDITORS = "editors";
    public static final String WITH_REVIEWERS = "reviewers";
    public static final String WITH_AUTHOR = "author";
    public static final String WITH_NOBODY = "nobody";

    /** What is owed (3.2). */
    public static final String OWED_REVIEWERS = "reviewers";
    public static final String OWED_DECISION = "decision";
    public static final String OWED_REVIEWS = "reviews";
    public static final String OWED_PUBLICATION = "publication";
    public static final String OWED_RELEASE = "release";
    public static final String OWED_CORRECTION = "correction";
    public static final String OWED_REVISION = "revision";
    public static final String OWED_PROOF = "proof";
    public static final String OWED_PASSING = "passing";

    private Submission submission;
    private String state;
    private boolean own;
    private String liesWith;
    private String owed;
    private int yetToAnswer;
    private int agreed;
    private int returned;
    private Typesetting typesetting;
    private boolean retracted;
    private boolean withheld;

    /** The submission, with the title of the latest revision. */
    public Submission getSubmission() {
        return submission;
    }

    public void setSubmission(Submission submission) {
        this.submission = submission;
    }

    /** The state of the work, in the words of WORK-1. */
    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    /**
     * Whether nothing more can come of it before the press:
     * published, rejected or withdrawn (2).
     */
    public boolean isSettled() {
        return Work.PUBLISHED.equals(state) || Work.REJECTED.equals(state)
               || Work.WITHDRAWN.equals(state);
    }

    /** Whether the reader submitted it: it is then not placed (3.4). */
    public boolean isOwn() {
        return own;
    }

    public void setOwn(boolean own) {
        this.own = own;
    }

    /** One of the WITH_ texts; null for a paper of the reader's own. */
    public String getLiesWith() {
        return liesWith;
    }

    public void setLiesWith(String liesWith) {
        this.liesWith = liesWith;
    }

    /** One of the OWED_ texts; null when it lies with nobody. */
    public String getOwed() {
        return owed;
    }

    public void setOwed(String owed) {
        this.owed = owed;
    }

    /** The open requests not yet answered and not lapsed (3.3). */
    public int getYetToAnswer() {
        return yetToAnswer;
    }

    public void setYetToAnswer(int yetToAnswer) {
        this.yetToAnswer = yetToAnswer;
    }

    /** The open requests agreed to that no review has answered. */
    public int getAgreed() {
        return agreed;
    }

    public void setAgreed(int agreed) {
        this.agreed = agreed;
    }

    /** The open requests a review has answered. */
    public int getReturned() {
        return returned;
    }

    public void setReturned(int returned) {
        this.returned = returned;
    }

    /**
     * The latest typesetting of the latest revision; null if there
     * is none, and for a settled paper (4.4).
     */
    public Typesetting getTypesetting() {
        return typesetting;
    }

    public void setTypesetting(Typesetting typesetting) {
        this.typesetting = typesetting;
    }

    /** Whether the article has been retracted (RETRACT-1). */
    public boolean isRetracted() {
        return retracted;
    }

    public void setRetracted(boolean retracted) {
        this.retracted = retracted;
    }

    /** Whether the text of the article is withheld (WITHHOLD-1). */
    public boolean isWithheld() {
        return withheld;
    }

    public void setWithheld(boolean withheld) {
        this.withheld = withheld;
    }
}
