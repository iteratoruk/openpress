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
 * The record that one text could not be put into its property.
 */
public class Refusal {

    private String name;
    private String text;
    private Class type;
    private Reason reason;

    public Refusal(String name, String text, Class type, Reason reason) {
        this.name = name;
        this.text = text;
        this.type = type;
        this.reason = reason;
    }

    /** The name of the property. */
    public String getName() {
        return name;
    }

    /** The text, as it was received. */
    public String getText() {
        return text;
    }

    /**
     * The type of the property, as the bean declares it; null if the
     * bean has no such property.
     */
    public Class getType() {
        return type;
    }

    public Reason getReason() {
        return reason;
    }
}
