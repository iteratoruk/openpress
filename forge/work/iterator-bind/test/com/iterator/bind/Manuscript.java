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
import java.util.Date;

/**
 * A bean for the tests to bind to.
 */
public class Manuscript {

    private String title;
    private int pages;
    private Date received;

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
