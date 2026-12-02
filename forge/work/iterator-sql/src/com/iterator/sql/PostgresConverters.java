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

import java.sql.Timestamp;

import com.iterator.commons.convert.ConverterRegistry;

/**
 * The converters for the boundary with a PostgreSQL database: those
 * of iterator-commons, except where PostgreSQL writes a value in a
 * way of its own.
 */
public class PostgresConverters {

    private PostgresConverters() {
    }

    /** A new registry.  Give a Mapper a Binder made with one. */
    public static ConverterRegistry registry() {
        ConverterRegistry registry = new ConverterRegistry();
        registry.register(Boolean.class, new PostgresBooleanConverter());
        registry.register(Boolean.TYPE, new PostgresBooleanConverter());
        registry.register(Timestamp.class, new PostgresTimestampConverter());
        return registry;
    }
}
