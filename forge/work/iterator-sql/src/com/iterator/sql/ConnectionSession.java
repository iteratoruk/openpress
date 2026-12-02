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

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * The session a Database gives to a piece of work: a mapper and a
 * borrowed connection, and the memory of whether a statement has
 * failed.  PostgreSQL abandons a transaction in which a statement
 * fails and thereafter accepts statements, and the commit, without
 * complaint; so this has to do the complaining.
 */
class ConnectionSession implements DatabaseSession {

    private Connection connection;
    private Mapper mapper;
    private DatabaseException failure;

    ConnectionSession(Connection connection, Mapper mapper) {
        this.connection = connection;
        this.mapper = mapper;
    }

    public int update(String name, Object bean) {
        ready(name);
        try {
            return mapper.update(connection, name, bean);
        } catch (SQLException e) {
            throw failed(name, e);
        }
    }

    public List query(String name, Object bean, Class rowClass) {
        ready(name);
        try {
            return mapper.query(connection, name, bean, rowClass);
        } catch (SQLException e) {
            throw failed(name, e);
        }
    }

    public Object queryOne(String name, Object bean, Class rowClass) {
        ready(name);
        try {
            return mapper.queryOne(connection, name, bean, rowClass);
        } catch (SQLException e) {
            throw failed(name, e);
        }
    }

    boolean hasFailed() {
        return failure != null;
    }

    /** What the first statement to fail threw; null if none has. */
    DatabaseException getFailure() {
        return failure;
    }

    /** The work is over and the connection is no longer this session's. */
    void finish() {
        connection = null;
    }

    /** Sees that the session can run a statement. */
    private void ready(String name) {
        if (connection == null) {
            throw new IllegalStateException("statement " + name
                    + ": the work this session was for is finished");
        }
        if (failure != null) {
            throw new DatabaseException("statement " + name + ": not run,"
                    + " the transaction having been abandoned: "
                    + failure.getMessage(), failure.getSQLException());
        }
    }

    private DatabaseException failed(String name, SQLException e) {
        // The driver ends its messages with a new line.
        failure = new DatabaseException("statement " + name + ": "
                                        + e.getMessage().trim(), e);
        return failure;
    }
}
