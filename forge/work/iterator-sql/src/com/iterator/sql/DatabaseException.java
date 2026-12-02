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

import java.sql.SQLException;

/**
 * The database, or the way to it, has failed.  It is not a checked
 * exception: there is seldom anything for the code in between to do
 * about it but let it pass and the transaction be rolled back.
 */
public class DatabaseException extends RuntimeException {

    private SQLException from;

    public DatabaseException(String message, SQLException from) {
        super(message);
        this.from = from;
    }

    /** What JDBC threw; null if this did not come of an SQLException. */
    public SQLException getSQLException() {
        return from;
    }
}
