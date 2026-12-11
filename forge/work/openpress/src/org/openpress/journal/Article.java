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
import java.util.ArrayList;
import java.util.List;

/**
 * A work published in an issue of a journal (note PUBLISH-1, 2): the
 * revision and the proof that were passed for press, and its number
 * among the articles of the volume, by which it is cited.
 */
public class Article {

    private int workNo;
    private String handle;
    private int issueNo;
    private int journalNo;
    private String journalCode;
    private String journalTitle;
    private int volume;
    private int issue;
    private int year;
    private int article;
    private int revisionNo;
    private int typesettingNo;
    private String proof;
    private Integer pages;
    private Timestamp publishedAt;
    private int publishedBy;
    private String title;
    private String authors;
    private List names = new ArrayList();
    private int corrections;
    private boolean retracted;
    private boolean withheld;

    public int getWorkNo() {
        return workNo;
    }

    public void setWorkNo(int workNo) {
        this.workNo = workNo;
    }

    public String getHandle() {
        return handle;
    }

    public void setHandle(String handle) {
        this.handle = handle;
    }

    public int getIssueNo() {
        return issueNo;
    }

    public void setIssueNo(int issueNo) {
        this.issueNo = issueNo;
    }

    public int getJournalNo() {
        return journalNo;
    }

    public void setJournalNo(int journalNo) {
        this.journalNo = journalNo;
    }

    public String getJournalCode() {
        return journalCode;
    }

    public void setJournalCode(String journalCode) {
        this.journalCode = journalCode;
    }

    public String getJournalTitle() {
        return journalTitle;
    }

    public void setJournalTitle(String journalTitle) {
        this.journalTitle = journalTitle;
    }

    public int getVolume() {
        return volume;
    }

    public void setVolume(int volume) {
        this.volume = volume;
    }

    public int getIssue() {
        return issue;
    }

    public void setIssue(int issue) {
        this.issue = issue;
    }

    /** The year its issue bears. */
    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        this.year = year;
    }

    /** Its number in the volume, from 1. */
    public int getArticle() {
        return article;
    }

    public void setArticle(int article) {
        this.article = article;
    }

    /** The revision that was published. */
    public int getRevisionNo() {
        return revisionNo;
    }

    public void setRevisionNo(int revisionNo) {
        this.revisionNo = revisionNo;
    }

    /** The typesetting that made the PDF. */
    public int getTypesettingNo() {
        return typesettingNo;
    }

    public void setTypesettingNo(int typesettingNo) {
        this.typesettingNo = typesettingNo;
    }

    /** The name of the PDF. */
    public String getProof() {
        return proof;
    }

    public void setProof(String proof) {
        this.proof = proof;
    }

    /** How many pages the PDF has. */
    public Integer getPages() {
        return pages;
    }

    public void setPages(Integer pages) {
        this.pages = pages;
    }

    public Timestamp getPublishedAt() {
        return publishedAt;
    }

    public void setPublishedAt(Timestamp publishedAt) {
        this.publishedAt = publishedAt;
    }

    /** The person who published it. */
    public int getPublishedBy() {
        return publishedBy;
    }

    public void setPublishedBy(int publishedBy) {
        this.publishedBy = publishedBy;
    }

    /** Its title, as the revision published has it. */
    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    /** Its authors in one line: A, B and C. */
    public String getAuthors() {
        return authors;
    }

    public void setAuthors(String authors) {
        this.authors = authors;
    }

    /** How many corrections have been published beside it (CORRECT-1). */
    /**
     * The names of the byline of the revision that was published,
     * each a String as the paper gives it, in order.
     */
    public List getNames() {
        return names;
    }

    public void setNames(List names) {
        this.names = names;
    }

    public int getCorrections() {
        return corrections;
    }

    public void setCorrections(int corrections) {
        this.corrections = corrections;
    }

    /** Whether its editors have retracted it (RETRACT-1). */
    public boolean isRetracted() {
        return retracted;
    }

    public void setRetracted(boolean retracted) {
        this.retracted = retracted;
    }

    /** Whether the press withholds its text (WITHHOLD-1). */
    public boolean isWithheld() {
        return withheld;
    }

    public void setWithheld(boolean withheld) {
        this.withheld = withheld;
    }

    /** How it is cited: The Stubbs Review 1 (2000), no. 3. */
    public String getCitation() {
        return journalTitle + " " + volume + " (" + year + "), no. "
               + article;
    }
}
