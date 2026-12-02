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

import java.io.StringReader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;

import junit.framework.TestCase;

import com.iterator.bind.Binder;

/**
 * Work done in transactions against the scratch database.  Section
 * numbers are those of the note doc/sql-5.txt.
 */
public class DatabaseTest extends TestCase {

    private static final String STATEMENTS =
        "-- name: insert\n"
        + "insert into sql_paper (id, title) values (:id, :title);\n"
        + "\n"
        + "-- name: byId\n"
        + "select id, title from sql_paper where id = :id;\n"
        + "\n"
        + "-- name: now\n"
        + "select 'now'::datetime as seen_at;\n"
        + "\n"
        + "-- name: titleAsPages\n"
        + "select id, title as pages from sql_paper;\n"
        + "\n"
        + "-- name: broken\n"
        + "insert into sql_papers (id) values (:id);\n";

    /** The test's own connection, to see what others can see. */
    private Connection onlooker;
    private Mapper mapper;
    private ConnectionPool pool;
    private Database database;

    public DatabaseTest(String name) {
        super(name);
    }

    // JUnit 2 declares setUp and tearDown without a throws clause.
    protected void setUp() {
        try {
            Class.forName("postgresql.Driver");
            String url = "jdbc:postgresql://127.0.0.1/openpress_test";
            onlooker = DriverManager.getConnection(url, "openpress",
                                                   "password");
            dropTable();
            run("create table sql_paper (id int4, title text)");
            mapper = new Mapper(
                    new StatementFile(new StringReader(STATEMENTS)),
                    new Binder(PostgresConverters.registry()));
            pool = new ConnectionPool(url, "openpress", "password", 1);
            database = new Database(pool, mapper);
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            pool.close();
            dropTable();
            onlooker.close();
        } catch (SQLException e) {
            throw new RuntimeException(e.toString());
        }
    }

    private void dropTable() throws SQLException {
        try {
            run("drop table sql_paper");
        } catch (SQLException thereWasNone) {
        }
    }

    private void run(String sql) throws SQLException {
        Statement statement = onlooker.createStatement();
        try {
            statement.executeUpdate(sql);
        } finally {
            statement.close();
        }
    }

    /** How many papers the onlooker can see. */
    private int papers() {
        try {
            Statement statement = onlooker.createStatement();
            try {
                ResultSet rows = statement.executeQuery(
                        "select count(*) from sql_paper");
                rows.next();
                return rows.getInt(1);
            } finally {
                statement.close();
            }
        } catch (SQLException e) {
            throw new RuntimeException(e.toString());
        }
    }

    private static Manuscript paper(int id, String title) {
        Manuscript paper = new Manuscript();
        paper.setId(id);
        paper.setTitle(title);
        return paper;
    }

    /** 5.1 */
    public void testWorkThatReturnsIsCommittedAndItsResultHandedBack() {
        final int[] seenMeanwhile = new int[1];

        Object result = database.transact(new Work() {
            public Object run(DatabaseSession session) {
                session.update("insert", paper(1, "One"));
                session.update("insert", paper(2, "Two"));
                seenMeanwhile[0] = papers();
                return session.queryOne("byId", paper(2, null),
                                        Manuscript.class);
            }
        });

        assertEquals("seen by others before the work was done",
                     0, seenMeanwhile[0]);
        assertEquals(2, papers());
        assertEquals("Two", ((Manuscript) result).getTitle());
    }

    /** 5.2 */
    public void testWorkThatThrowsIsRolledBackAndTheExceptionPassedOn() {
        final RuntimeException thrown = new IllegalArgumentException("no");
        try {
            database.transact(new Work() {
                public Object run(DatabaseSession session) {
                    session.update("insert", paper(1, "One"));
                    throw thrown;
                }
            });
            fail("nothing thrown");
        } catch (RuntimeException e) {
            assert(e == thrown);
        }
        assertEquals(0, papers());
    }

    /** 5.1, 2.3, 4.5 */
    public void testATransactionBeginsWhenItsWorkDoes() throws Exception {
        Work askTheTime = new Work() {
            public Object run(DatabaseSession session) {
                return session.queryOne("now", null, Manuscript.class);
            }
        };
        // The pool has one connection, so the second piece of work
        // has the connection the first one used.
        database.transact(askTheTime);
        Thread.sleep(3000);
        Timestamp before = ((Manuscript) mapper.queryOne(onlooker, "now",
                null, Manuscript.class)).getSeenAt();

        Timestamp inside =
                ((Manuscript) database.transact(askTheTime)).getSeenAt();

        assert("the transaction began at " + inside
               + ", before its work, which began after " + before,
               !inside.before(before));
    }

    /** The connection the pool of one will lend next. */
    private Connection inThePool() throws SQLException {
        Connection connection = pool.take();
        pool.giveBack(connection);
        return connection;
    }

    /** 5.3 */
    public void testAStatementThatFailsIsADatabaseExceptionNamingIt() {
        try {
            database.transact(new Work() {
                public Object run(DatabaseSession session) {
                    session.update("insert", paper(1, "One"));
                    return new Integer(session.update("broken", paper(2, "")));
                }
            });
            fail("nothing thrown");
        } catch (DatabaseException e) {
            assert(e.getMessage(),
                   e.getMessage().startsWith("statement broken: "));
            assertEquals("statement broken: ERROR:  sql_papers: Table does"
                         + " not exist.", e.getMessage());
            assert(e.getSQLException() != null);
        }
        assertEquals(0, papers());
    }

    /** 5.4 */
    public void testWorkThatCatchesAFailureAndReturnsIsNotCommitted() {
        try {
            database.transact(new Work() {
                public Object run(DatabaseSession session) {
                    session.update("insert", paper(1, "One"));
                    try {
                        session.update("broken", paper(2, "Two"));
                    } catch (DatabaseException pressOn) {
                    }
                    return "done";
                }
            });
            fail("the work was taken as done");
        } catch (DatabaseException e) {
            assert(e.getMessage(), e.getMessage().startsWith(
                    "the transaction was abandoned: statement broken: "));
            assert(e.getSQLException() != null);
        }
        assertEquals(0, papers());
    }

    /** 5.5 */
    public void testAFailedSessionRefusesFurtherStatements() {
        final String[] refusal = new String[1];
        try {
            database.transact(new Work() {
                public Object run(DatabaseSession session) {
                    try {
                        session.update("broken", paper(1, "One"));
                    } catch (DatabaseException pressOn) {
                    }
                    try {
                        session.update("insert", paper(2, "Two"));
                    } catch (DatabaseException e) {
                        refusal[0] = e.getMessage();
                    }
                    return null;
                }
            });
        } catch (DatabaseException expected) {
        }
        assert("the statement after the failure was accepted",
               refusal[0] != null);
        assert(refusal[0], refusal[0].startsWith(
                "statement insert: not run, the transaction having been"
                + " abandoned: statement broken: "));
    }

    /** 5.6 */
    public void testTheConnectionOfAFailedSessionIsDiscarded()
            throws SQLException {
        Connection used = inThePool();
        try {
            database.transact(new Work() {
                public Object run(DatabaseSession session) {
                    return new Integer(session.update("broken", paper(1, "")));
                }
            });
        } catch (DatabaseException expected) {
        }
        assert(used.isClosed());

        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return new Integer(session.update("insert", paper(1, "One")));
            }
        });
        assertEquals(1, papers());
    }

    /** 5.2, 5.6 */
    public void testTheConnectionOfWorkThatThrewIsLentAgain()
            throws SQLException {
        Connection used = inThePool();
        try {
            database.transact(new Work() {
                public Object run(DatabaseSession session) {
                    throw new IllegalArgumentException("no");
                }
            });
        } catch (IllegalArgumentException expected) {
        }
        assert(inThePool() == used);
        assert(used.getAutoCommit());
    }

    /** 5.7 */
    public void testAFinishedSessionCannotBeUsed() {
        final DatabaseSession[] kept = new DatabaseSession[1];
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                kept[0] = session;
                return null;
            }
        });
        try {
            kept[0].update("insert", paper(1, "One"));
            fail("a finished session ran a statement");
        } catch (IllegalStateException expected) {
        }
        assertEquals(0, papers());
    }

    /** 5.8 */
    public void testARowThatCannotBeBoundDoesNotFailTheSession() {
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                session.update("insert", paper(1, "One"));
                try {
                    session.query("titleAsPages", null, Manuscript.class);
                    fail("the row was bound");
                } catch (MappingException expected) {
                }
                session.update("insert", paper(2, "Two"));
                return null;
            }
        });
        assertEquals(2, papers());
    }
}
