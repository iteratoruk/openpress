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

/**
 * Where work is taken to be done in a transaction.
 *
 * <pre>
 *     Manuscript found = (Manuscript) database.transact(new Work() {
 *         public Object run(DatabaseSession session) {
 *             session.update("manuscript.insert", manuscript);
 *             return session.queryOne("manuscript.byId", manuscript,
 *                                     Manuscript.class);
 *         }
 *     });
 * </pre>
 *
 * <p>Work MUST NOT call transact in its turn; code that is to share
 * the transaction is handed the session.  A database may be shared,
 * and used by many threads at once.
 */
public class Database {

    private ConnectionPool pool;
    private Mapper mapper;

    public Database(ConnectionPool pool, Mapper mapper) {
        this.pool = pool;
        this.mapper = mapper;
    }

    /**
     * Does a piece of work in a transaction of its own.  If the work
     * returns, the transaction is committed; if it throws, the
     * transaction is rolled back and what it threw is thrown on.
     *
     * @return what the work returned
     * @exception DatabaseException if the database failed, though
     *            the work caught the exception and returned
     */
    public Object transact(Work work) {
        Connection connection;
        try {
            connection = pool.take();
        } catch (SQLException e) {
            throw new DatabaseException("no connection to be had: "
                                        + e.getMessage(), e);
        }
        ConnectionSession session = new ConnectionSession(connection, mapper);
        // Whether the connection is fit to be lent again.
        boolean sound = false;
        try {
            connection.setAutoCommit(false);
            Object result;
            try {
                result = work.run(session);
            } catch (RuntimeException e) {
                sound = undone(connection) && !session.hasFailed();
                throw e;
            } catch (Error e) {
                sound = undone(connection) && !session.hasFailed();
                throw e;
            }
            if (session.hasFailed()) {
                // The database would take a commit now without a
                // murmur, and keep nothing.
                undone(connection);
                DatabaseException failure = session.getFailure();
                throw new DatabaseException("the transaction was abandoned: "
                        + failure.getMessage(), failure.getSQLException());
            }
            connection.commit();
            // Not left for the pool: with auto-commit off the next
            // transaction would begin now, and its clock with it.
            connection.setAutoCommit(true);
            sound = true;
            return result;
        } catch (SQLException e) {
            throw new DatabaseException("the transaction could not be begun"
                    + " or committed: " + e.getMessage(), e);
        } finally {
            session.finish();
            if (sound) {
                pool.giveBack(connection);
            } else {
                pool.discard(connection);
            }
        }
    }

    /**
     * Rolls back, and puts the connection back in auto-commit.
     *
     * @return whether that went well
     */
    private static boolean undone(Connection connection) {
        try {
            connection.rollback();
            connection.setAutoCommit(true);
            return true;
        } catch (SQLException e) {
            return false;
        }
    }
}
