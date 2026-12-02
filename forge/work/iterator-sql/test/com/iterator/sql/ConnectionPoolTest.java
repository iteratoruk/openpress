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
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import junit.framework.TestCase;

/**
 * Lending connections to the scratch database.  Section numbers are
 * those of the note doc/sql-5.txt.
 */
public class ConnectionPoolTest extends TestCase {

    private ConnectionPool pool;

    public ConnectionPoolTest(String name) {
        super(name);
    }

    // JUnit 2 declares setUp and tearDown without a throws clause.
    protected void setUp() {
        try {
            Class.forName("postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e.toString());
        }
        pool = poolOf(2);
    }

    protected void tearDown() {
        pool.close();
    }

    private ConnectionPool poolOf(int size) {
        return new ConnectionPool("jdbc:postgresql://127.0.0.1/openpress_test",
                                  "openpress", "password", size);
    }

    private int answer(Connection connection) throws SQLException {
        Statement statement = connection.createStatement();
        try {
            ResultSet rows = statement.executeQuery("select 6*7");
            rows.next();
            return rows.getInt(1);
        } finally {
            statement.close();
        }
    }

    /** 4.1, 4.5 */
    public void testAConnectionIsLentOpenAndInAutoCommit()
            throws SQLException {
        Connection connection = pool.take();
        assertEquals(42, answer(connection));
        assert(connection.getAutoCommit());
        pool.giveBack(connection);
    }

    /** 4.2 */
    public void testAConnectionGivenBackIsLentAgain() throws SQLException {
        Connection first = pool.take();
        pool.giveBack(first);
        assert(pool.take() == first);
    }

    /** One who asks the pool for a connection, on a thread of its own. */
    private static class Taker extends Thread {
        private ConnectionPool from;
        Connection taken;
        String trouble;

        Taker(ConnectionPool from) {
            this.from = from;
        }

        public void run() {
            try {
                Connection connection = from.take();
                synchronized (this) {
                    taken = connection;
                }
            } catch (Exception e) {
                trouble = e.toString();
            }
        }

        synchronized Connection soFar() {
            return taken;
        }
    }

    /** 4.1, 4.3 */
    public void testWhenAllAreLentARequestWaitsForOneToComeBack()
            throws Exception {
        ConnectionPool one = poolOf(1);
        try {
            Connection only = one.take();
            Taker taker = new Taker(one);
            taker.start();
            Thread.sleep(1000);
            assert("lent a second from a pool of one",
                   taker.soFar() == null);
            one.giveBack(only);
            taker.join(10000);
            assert(taker.trouble, taker.trouble == null);
            assert(taker.soFar() == only);
        } finally {
            one.close();
        }
    }

    /** 4.4 */
    public void testADiscardedConnectionIsClosedAndReplaced()
            throws SQLException {
        ConnectionPool one = poolOf(1);
        try {
            Connection bad = one.take();
            one.discard(bad);
            assert(bad.isClosed());
            Connection next = one.take();
            assert(next != bad);
            assertEquals(42, answer(next));
        } finally {
            one.close();
        }
    }

    /** 4.6 */
    public void testClosingClosesIdleConnectionsAndTheOthersAsTheyReturn()
            throws SQLException {
        Connection idle = pool.take();
        Connection lent = pool.take();
        pool.giveBack(idle);
        pool.close();
        assert(idle.isClosed());
        assert(!lent.isClosed());
        pool.giveBack(lent);
        assert(lent.isClosed());
    }

    /** 4.6 */
    public void testAClosedPoolLendsNothing() throws SQLException {
        pool.close();
        try {
            pool.take();
            fail("lent a connection");
        } catch (IllegalStateException expected) {
        }
    }
}
