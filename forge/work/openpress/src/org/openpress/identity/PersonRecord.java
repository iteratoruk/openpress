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

import java.util.ArrayList;
import java.util.List;

/**
 * The record the press keeps of a person who has a handle (note
 * doc/identity.txt, IDENT-1, 3).
 */
public class PersonRecord {

    private List otherHandles = new ArrayList();
    private List otherNames = new ArrayList();
    private List members = new ArrayList();
    private int personNo;
    private String name;
    private String handle;
    private Timestamp givenAt;
    private int number;

    public int getPersonNo() {
        return personNo;
    }

    public void setPersonNo(int personNo) {
        this.personNo = personNo;
    }

    /** The name as the press writes it. */
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getHandle() {
        return handle;
    }

    public void setHandle(String handle) {
        this.handle = handle;
    }

    /** When the handle was given. */
    public Timestamp getGivenAt() {
        return givenAt;
    }

    public void setGivenAt(Timestamp givenAt) {
        this.givenAt = givenAt;
    }

    /** The number of a handle about to be given. */
    public int getNumber() {
        return number;
    }

    public void setNumber(int number) {
        this.number = number;
    }

    /**
     * The other handles that lead to this person, each a String,
     * in the order they were given; empty for most (IDENT-2, 6.3).
     */
    public List getOtherHandles() {
        return otherHandles;
    }

    public void setOtherHandles(List otherHandles) {
        this.otherHandles = otherHandles;
    }

    /**
     * The other names the person is recorded under, each a String,
     * where they differ from the one that heads (IDENT-3, 3.4).
     */
    public List getOtherNames() {
        return otherNames;
    }

    public void setOtherNames(List otherNames) {
        this.otherNames = otherNames;
    }

    /**
     * The numbers of the records that are this one person, each an
     * Integer (IDENT-3, 3.3).
     */
    public List getMembers() {
        return members;
    }

    public void setMembers(List members) {
        this.members = members;
    }

    /** Whether a record is one of those of this person (IDENT-3, 3.8). */
    public boolean isOf(int personNo) {
        return this.personNo == personNo
               || members.contains(new Integer(personNo));
    }
}
