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
 * One asking of one person to review one work, and their answer
 * (note REVIEW-1, 2 and 7).  Some of what is here is read with it
 * from elsewhere: the handle and title of the work, its journal, and
 * the name and address of the editor who asked.
 */
public class ReviewRequest {

    public static final String AGREED = "agreed";
    public static final String DECLINED = "declined";

    /** Not answered, and still within its time. */
    public static final String ASKED = "asked";

    /** Not answered within its time. */
    public static final String LAPSED = "lapsed";

    private int requestNo;
    private int workNo;
    private String handle;
    private String title;
    private String journalTitle;
    private int askedBy;
    private String askerName;
    private String askerAddress;
    private String name;
    private String address;
    private String addressKey;
    private String tokenDigest;
    private String lifetime;
    private Timestamp askedAt;
    private Timestamp expiresAt;
    private boolean lapsed;
    private String answer;
    private Timestamp answeredAt;
    private Integer personNo;
    private String answeredAs;
    private int asked;
    private Review review;
    private boolean closed;

    /**
     * How the request stands (3.3): "asked", "agreed", "declined" or
     * "lapsed".
     */
    public String getStanding() {
        if (answer != null) {
            return answer;
        }
        return lapsed ? LAPSED : ASKED;
    }

    public int getRequestNo() {
        return requestNo;
    }

    public void setRequestNo(int requestNo) {
        this.requestNo = requestNo;
    }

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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getJournalTitle() {
        return journalTitle;
    }

    public void setJournalTitle(String journalTitle) {
        this.journalTitle = journalTitle;
    }

    public int getAskedBy() {
        return askedBy;
    }

    public void setAskedBy(int askedBy) {
        this.askedBy = askedBy;
    }

    public String getAskerName() {
        return askerName;
    }

    public void setAskerName(String askerName) {
        this.askerName = askerName;
    }

    public String getAskerAddress() {
        return askerAddress;
    }

    public void setAskerAddress(String askerAddress) {
        this.askerAddress = askerAddress;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getAddressKey() {
        return addressKey;
    }

    public void setAddressKey(String addressKey) {
        this.addressKey = addressKey;
    }

    public String getTokenDigest() {
        return tokenDigest;
    }

    public void setTokenDigest(String tokenDigest) {
        this.tokenDigest = tokenDigest;
    }

    public String getLifetime() {
        return lifetime;
    }

    public void setLifetime(String lifetime) {
        this.lifetime = lifetime;
    }

    public Timestamp getAskedAt() {
        return askedAt;
    }

    public void setAskedAt(Timestamp askedAt) {
        this.askedAt = askedAt;
    }

    public Timestamp getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Timestamp expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean isLapsed() {
        return lapsed;
    }

    public void setLapsed(boolean lapsed) {
        this.lapsed = lapsed;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public Timestamp getAnsweredAt() {
        return answeredAt;
    }

    public void setAnsweredAt(Timestamp answeredAt) {
        this.answeredAt = answeredAt;
    }

    public Integer getPersonNo() {
        return personNo;
    }

    public void setPersonNo(Integer personNo) {
        this.personNo = personNo;
    }

    public String getAnsweredAs() {
        return answeredAs;
    }

    public void setAnsweredAs(String answeredAs) {
        this.answeredAs = answeredAs;
    }

    public int getAsked() {
        return asked;
    }

    public void setAsked(int asked) {
        this.asked = asked;
    }

    /** The review that answers it, once returned (REVIEW-2, 6.4). */
    public Review getReview() {
        return review;
    }

    public void setReview(Review review) {
        this.review = review;
    }

    /**
     * Whether a decision on the work has been made since this was
     * asked, which closes it (DECISION-1, 6.1).
     */
    public boolean isClosed() {
        return closed;
    }

    public void setClosed(boolean closed) {
        this.closed = closed;
    }
}
