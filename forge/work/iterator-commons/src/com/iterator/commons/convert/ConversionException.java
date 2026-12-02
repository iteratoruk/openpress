/*
 * iterator-commons: logging, I/O, string and type conversion, configuration.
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
package com.iterator.commons.convert;

/**
 * Thrown when a piece of text cannot be read as a value of the type
 * that was asked for.  It carries the text and the type, so that
 * whoever supplied the text can be told what was wrong with it.
 */
public class ConversionException extends Exception {

    private String text;
    private Class type;

    public ConversionException(String text, Class type) {
        super("\"" + text + "\" cannot be read as " + type.getName());
        this.text = text;
        this.type = type;
    }

    /** The text that was refused. */
    public String getText() {
        return text;
    }

    /** The type the text was to have become. */
    public Class getType() {
        return type;
    }
}
