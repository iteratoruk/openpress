/*
 * iterator-sql: statements of SQL, written by hand, bound to objects.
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
package com.iterator.sql;

import com.iterator.commons.convert.ConversionException;
import com.iterator.commons.convert.Converter;

/**
 * Truth values as PostgreSQL writes them, "t" and "f".
 */
public class PostgresBooleanConverter implements Converter {

    public Object fromText(String text) throws ConversionException {
        if (text.equals("t")) {
            return Boolean.TRUE;
        }
        if (text.equals("f")) {
            return Boolean.FALSE;
        }
        throw new ConversionException(text, Boolean.class);
    }

    public String toText(Object value) {
        return ((Boolean) value).booleanValue() ? "t" : "f";
    }
}
