/*
 * iterator-bind: binds text to the properties of beans.
 * Copyright (C) 2000 Iterator Ltd.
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
package com.iterator.bind;

import java.beans.PropertyVetoException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * A bean for the tests to bind to.
 */
public class Manuscript {

    private String title;
    private int pages;
    private Date received;
    private Author corresponding;
    private Journal journal;
    private List authors = new ArrayList();
    private String[] keywords = new String[0];
    private Author[] editors;
    private List referees = new ArrayList();
    private List notes = new ArrayList();

    /** A nested bean: the author to whom letters are sent. */
    public Author getCorresponding() {
        return corresponding;
    }

    public void setCorresponding(Author corresponding) {
        this.corresponding = corresponding;
    }

    /** An indexed property: the authors, in the order of the title page. */
    public Author getAuthor(int index) {
        return (Author) authors.get(index);
    }

    /** A manuscript will not have more than five authors. */
    public void setAuthor(int index, Author author)
            throws PropertyVetoException {
        if (index >= 5) {
            throw new PropertyVetoException("more than five authors", null);
        }
        while (authors.size() <= index) {
            authors.add(null);
        }
        authors.set(index, author);
    }

    /**
     * An indexed property kept as the JavaBeans specification describes:
     * the indexed methods reach the members there are, and only the
     * array methods change how many there are.
     */
    public String getKeyword(int index) {
        return keywords[index];
    }

    public void setKeyword(int index, String keyword) {
        keywords[index] = keyword;
    }

    public String[] getKeyword() {
        return keywords;
    }

    public void setKeyword(String[] keywords) {
        this.keywords = keywords;
    }

    /** A property whose value is an array, with no indexed methods. */
    public Author[] getEditors() {
        return editors;
    }

    public void setEditors(Author[] editors) {
        this.editors = editors;
    }

    /** A property whose value is a List of beans. */
    public List getReferees() {
        return referees;
    }

    /** A property whose value is a List of strings. */
    public List getNotes() {
        return notes;
    }

    /** A property that holds an object with no properties of its own. */
    public Object getAttachment() {
        return new Object();
    }

    /** A property that can be set and cannot be read. */
    public void setEmbargo(String embargo) {
    }

    /** A nested bean of a type the binder cannot create. */
    public Journal getJournal() {
        return journal;
    }

    public void setJournal(Journal journal) {
        this.journal = journal;
    }

    /** A property that can be read and not written. */
    public String getReference() {
        return "MS-1";
    }

    public String getTitle() {
        return title;
    }

    /** Fails, as a faulty bean might, when given the title "Boom". */
    public void setTitle(String title) {
        if ("Boom".equals(title)) {
            throw new IllegalStateException("the bean is at fault");
        }
        this.title = title;
    }

    public int getPages() {
        return pages;
    }

    /** A manuscript will not have fewer pages than none. */
    public void setPages(int pages) throws PropertyVetoException {
        if (pages < 0) {
            throw new PropertyVetoException("fewer pages than none", null);
        }
        this.pages = pages;
    }

    public Date getReceived() {
        return received;
    }

    public void setReceived(Date received) {
        this.received = received;
    }
}
