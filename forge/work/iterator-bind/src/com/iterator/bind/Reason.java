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

/**
 * Why a text was refused.  The reasons are the constants of this class
 * and there are no others, so they may be compared with ==.
 */
public final class Reason {

    /** The text is not a value of the property's type. */
    public static final Reason NOT_A_VALUE = new Reason("not a value of the type");

    /** The bean has no property of that name that can be written. */
    public static final Reason NO_SUCH_PROPERTY = new Reason("no such property");

    /**
     * No text can become a value of the property's type, there being no
     * converter for it.  The property may be a nested bean named as if
     * it were a value, or the program may have a converter missing.
     */
    public static final Reason NO_CONVERTER = new Reason("no converter for the type");

    /** The bean would not accept the value. */
    public static final Reason VETOED = new Reason("vetoed by the bean");

    private String description;

    private Reason(String description) {
        this.description = description;
    }

    public String toString() {
        return description;
    }
}
