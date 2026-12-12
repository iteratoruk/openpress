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

import java.util.ArrayList;
import java.util.List;

/**
 * A name as it is written at a place in the byline of a published
 * article, with the person it is now identified with, if any (note
 * doc/identity.txt, IDENT-1, 1 and 4.1).
 */
public class Attribution {

    private int identificationNo;
    private Objection objection;
    private Proposal proposal;
    private Claim claim;
    private int workNo;
    private int revisionNo;
    private int place;
    private String name;
    private String affiliation;
    private Integer personNo;
    private List persons = new ArrayList();
    private String personName;
    private String handle;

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

    /** Its place in the byline, from 1. */
    public int getPlace() {
        return place;
    }

    public void setPlace(int place) {
        this.place = place;
    }

    /** The name as the paper writes it. */
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAffiliation() {
        return affiliation;
    }

    public void setAffiliation(String affiliation) {
        this.affiliation = affiliation;
    }

    /** The person it is identified with; null for nobody. */
    public Integer getPersonNo() {
        return personNo;
    }

    public void setPersonNo(Integer personNo) {
        this.personNo = personNo;
    }

    /** The name of that person as the press writes it. */
    public String getPersonName() {
        return personName;
    }

    public void setPersonName(String personName) {
        this.personName = personName;
    }

    /** The handle of that person. */
    public String getHandle() {
        return handle;
    }

    public void setHandle(String handle) {
        this.handle = handle;
    }

    /**
     * What the submitter proposes of this name; null if nothing
     * (IDENT-2, 3.5).
     */
    public Proposal getProposal() {
        return proposal;
    }

    public void setProposal(Proposal proposal) {
        this.proposal = proposal;
    }

    /**
     * The claim of this name that waits for the editors; null if
     * none (IDENT-2, 4.2).
     */
    public Claim getClaim() {
        return claim;
    }

    public void setClaim(Claim claim) {
        this.claim = claim;
    }

    /** The number of the identification that stands; 0 if none. */
    public int getIdentificationNo() {
        return identificationNo;
    }

    public void setIdentificationNo(int identificationNo) {
        this.identificationNo = identificationNo;
    }

    /**
     * The objection of the person to the identification that
     * stands, which no editor has answered; null if none (IDENT-2,
     * 5.2).
     */
    public Objection getObjection() {
        return objection;
    }

    public void setObjection(Objection objection) {
        this.objection = objection;
    }

    /**
     * Whether readers are shown the person: one is identified, and
     * has not objected without an answer (IDENT-2, 5.2).
     */
    public boolean isShown() {
        return personNo != null && objection == null;
    }

    /**
     * The numbers of the records of the person it is identified
     * with, each an Integer; empty for nobody (IDENT-3, 3.3).
     */
    public List getPersons() {
        return persons;
    }

    public void setPersons(List persons) {
        this.persons = persons;
    }

    /**
     * Whether it is identified with the person a record is one of
     * (IDENT-3, 3.8).
     */
    public boolean isOf(int personNo) {
        return this.personNo != null
               && (this.personNo.intValue() == personNo
                   || persons.contains(new Integer(personNo)));
    }
}
