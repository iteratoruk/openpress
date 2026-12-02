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
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Holds connections to one database, open, and lends them.  There
 * are never more open than the size the pool was made with; when all
 * are lent, whoever asks for one waits.
 *
 * <p>Whoever takes a connection MUST give it back or discard it, in a
 * finally clause.  A connection is lent in auto-commit and is to
 * come back so.
 */
public class ConnectionPool {

    private String url;
    private String user;
    private String password;
    private int size;

    /** Connections open and not lent. */
    private List idle = new ArrayList();

    /** How many are open, lent or not. */
    private int open = 0;

    private boolean closed = false;

    /**
     * @param size the most connections to have open at once
     */
    public ConnectionPool(String url, String user, String password,
                          int size) {
        this.url = url;
        this.user = user;
        this.password = password;
        this.size = size;
    }

    /**
     * Lends a connection, waiting for one if all are lent.
     *
     * @exception IllegalStateException if the pool has been closed
     */
    public synchronized Connection take() throws SQLException {
        while (true) {
            if (closed) {
                throw new IllegalStateException("the pool is closed");
            }
            if (!idle.isEmpty()) {
                return (Connection) idle.remove(idle.size() - 1);
            }
            if (open < size) {
                Connection connection =
                        DriverManager.getConnection(url, user, password);
                open++;
                return connection;
            }
            try {
                wait();
            } catch (InterruptedException e) {
                throw new IllegalStateException(
                        "interrupted waiting for a connection");
            }
        }
    }

    /** Takes back a connection that is fit to be lent again. */
    public synchronized void giveBack(Connection connection) {
        if (closed) {
            shut(connection);
        } else {
            idle.add(connection);
        }
        notifyAll();
    }

    /**
     * Takes back a connection that is not to be lent again, and
     * closes it.
     */
    public synchronized void discard(Connection connection) {
        shut(connection);
        notifyAll();
    }

    /**
     * Closes the idle connections.  Those lent are closed as they
     * come back.
     */
    public synchronized void close() {
        closed = true;
        while (!idle.isEmpty()) {
            shut((Connection) idle.remove(idle.size() - 1));
        }
        notifyAll();
    }

    private void shut(Connection connection) {
        open--;
        try {
            connection.close();
        } catch (SQLException itIsGoneAnyway) {
        }
    }
}
