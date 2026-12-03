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

import java.io.IOException;
import java.io.StringReader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import junit.framework.TestCase;

/**
 * Changes to the tables, applied to the scratch database.  Section
 * numbers are those of the note doc/sql-6.txt.
 */
public class DatabaseMigratorTest extends TestCase {

    private static final String URL =
            "jdbc:postgresql://127.0.0.1/openpress_test";

    private static final String[] TABLES = {
        "mig_paper", "mig_author", "mig_job", "schema_change"
    };

    /** The test's own connection, to see what is there. */
    private Connection onlooker;
    private ConnectionPool pool;

    public DatabaseMigratorTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            Class.forName("postgresql.Driver");
            onlooker = DriverManager.getConnection(URL, "openpress",
                                                   "password");
            drop();
            pool = new ConnectionPool(URL, "openpress", "password", 1);
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            pool.close();
            drop();
            onlooker.close();
        } catch (SQLException e) {
            throw new RuntimeException(e.toString());
        }
    }

    private void drop() {
        for (int i = 0; i < TABLES.length; i++) {
            try {
                run("drop table " + TABLES[i]);
            } catch (SQLException thereWasNone) {
            }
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

    /** The one value a query gives, as text; null if no table. */
    private String found(String sql) {
        try {
            Statement statement = onlooker.createStatement();
            try {
                ResultSet rows = statement.executeQuery(sql);
                rows.next();
                return rows.getString(1);
            } finally {
                statement.close();
            }
        } catch (SQLException e) {
            return null;
        }
    }

    private static SchemaChange change(int number, String name, String sql) {
        try {
            return new SchemaChange(number, name,
                    new StatementFile(new StringReader(sql)));
        } catch (IOException e) {
            throw new RuntimeException(e.toString());
        }
    }

    private static final SchemaChange PAPERS = change(1, "papers",
            "-- name: paper\n"
            + "create table mig_paper (id int4, title text);\n"
            + "\n"
            + "-- name: first\n"
            + "insert into mig_paper (id, title)"
            + " values (1, 'On Small Particles');\n");

    private static final SchemaChange AUTHORS = change(2, "authors",
            "-- name: author\n"
            + "create table mig_author (paper int4, name text);\n"
            + "\n"
            + "-- name: pages\n"
            + "alter table mig_paper add column pages int4;\n");

    private static final SchemaChange BROKEN = change(2, "broken",
            "-- name: author\n"
            + "create table mig_author (paper int4, name text);\n"
            + "\n"
            + "-- name: mistake\n"
            + "alter table mig_papers add column pages int4;\n");

    private DatabaseMigrator migrator(SchemaChange[] changes) {
        return new DatabaseMigrator(pool, "journal", changes);
    }

    /** 3.2, 3.4 */
    public void testEveryChangeIsAppliedInOrderAndRecorded() {
        int applied = migrator(new SchemaChange[] { PAPERS, AUTHORS })
                .migrate();
        assertEquals(2, applied);
        assertEquals("On Small Particles",
                     found("select title from mig_paper where id = 1"));
        assertEquals("0", found("select count(*) from mig_author"));
        assertEquals("1", found("select count(*) from mig_paper"
                                + " where pages is null"));
        assertEquals("2", found("select count(*) from schema_change"
                                + " where series = 'journal'"));
        assertEquals("papers", found("select name from schema_change"
                                     + " where number = 1"));
        assertEquals("authors", found("select name from schema_change"
                                      + " where number = 2"));
        assertEquals("1", found("select count(*) from schema_change"
                + " where number = 2 and applied_at <= 'now'::datetime"
                + " and applied_at > 'now'::datetime - '1 hour'::timespan"));
    }

    /** 3.2 */
    public void testADatabaseThatHasHadThemAllIsLeftAlone() {
        migrator(new SchemaChange[] { PAPERS }).migrate();
        assertEquals(0, migrator(new SchemaChange[] { PAPERS }).migrate());
        assertEquals("1", found("select count(*) from mig_paper"));
    }

    /** 3.2 */
    public void testOnlyWhatIsPendingIsApplied() {
        migrator(new SchemaChange[] { PAPERS }).migrate();
        DatabaseMigrator later =
                migrator(new SchemaChange[] { PAPERS, AUTHORS });
        List pending = later.pending();
        assertEquals(1, pending.size());
        assert(pending.get(0) == AUTHORS);
        assertEquals(1, later.migrate());
        assertEquals("1", found("select count(*) from mig_paper"));
        assertEquals("0", found("select count(*) from mig_author"));
        assertEquals(0, later.pending().size());
    }

    /** 3.3 */
    public void testAChangeThatFailsLeavesNothingOfItself() {
        try {
            migrator(new SchemaChange[] { PAPERS, BROKEN }).migrate();
            fail("migrated");
        } catch (DatabaseException e) {
            assert(e.getMessage(), e.getMessage().startsWith(
                    "journal, change 2 (broken), statement mistake: "));
        }
        assertEquals("1", found("select count(*) from mig_paper"));
        assert("a table of the failed change is there",
               found("select count(*) from mig_author") == null);
        assertEquals("1", found("select count(*) from schema_change"));
    }

    /** 3.6 */
    public void testAnOldProgramOnANewDatabaseIsRefused() {
        migrator(new SchemaChange[] { PAPERS, AUTHORS }).migrate();
        DatabaseMigrator old = migrator(new SchemaChange[] { PAPERS });
        try {
            old.migrate();
            fail("migrated");
        } catch (IllegalStateException e) {
            assert(e.getMessage(), e.getMessage().indexOf("authors") >= 0);
        }
        try {
            old.check();
            fail("passed");
        } catch (IllegalStateException expected) {
        }
    }

    /** 3.6 */
    public void testAChangeKnownByAnotherNameIsRefused() {
        migrator(new SchemaChange[] { PAPERS }).migrate();
        SchemaChange renamed = change(1, "manuscripts",
                "-- name: x\ncreate table mig_job (id int4);\n");
        try {
            migrator(new SchemaChange[] { renamed, AUTHORS }).migrate();
            fail("migrated");
        } catch (IllegalStateException e) {
            assert(e.getMessage(), e.getMessage().indexOf("papers") >= 0);
            assert(e.getMessage(),
                   e.getMessage().indexOf("manuscripts") >= 0);
        }
        assert(found("select count(*) from mig_author") == null);
    }

    /** 3.7 */
    public void testChecking() {
        DatabaseMigrator migrator =
                migrator(new SchemaChange[] { PAPERS, AUTHORS });
        try {
            migrator.check();
            fail("passed on an empty database");
        } catch (IllegalStateException e) {
            assert(e.getMessage(), e.getMessage().indexOf("papers") >= 0);
            assert(e.getMessage(), e.getMessage().indexOf("authors") >= 0);
        }
        assert("checking changed something",
               found("select count(*) from mig_paper") == null);
        migrator.migrate();
        migrator.check();
    }

    /** 3.1 */
    public void testNumbersRunFromOneWithoutAGap() {
        try {
            migrator(new SchemaChange[] { AUTHORS });
            fail("began at 2");
        } catch (IllegalArgumentException expected) {
        }
        try {
            migrator(new SchemaChange[] { PAPERS,
                    change(3, "third", "-- name: x\nselect 1;\n") });
            fail("a gap");
        } catch (IllegalArgumentException e) {
            assert(e.getMessage(), e.getMessage().indexOf("third") >= 0);
        }
        try {
            migrator(new SchemaChange[] { PAPERS, PAPERS });
            fail("twice");
        } catch (IllegalArgumentException expected) {
        }
    }

    /** 3.8 */
    public void testSeriesDoNotConcernOneAnother() {
        migrator(new SchemaChange[] { PAPERS, AUTHORS }).migrate();
        DatabaseMigrator queue = new DatabaseMigrator(pool, "queue",
                new SchemaChange[] { change(1, "jobs",
                        "-- name: job\ncreate table mig_job (id int4);\n") });
        assertEquals(1, queue.pending().size());
        assertEquals(1, queue.migrate());
        queue.check();
        assertEquals("0", found("select count(*) from mig_job"));
        migrator(new SchemaChange[] { PAPERS, AUTHORS }).check();
    }

    /** 3.9 */
    public void testAChangeKeptBesideTheClasses() {
        SchemaChange change = SchemaChange.beside(
                DatabaseMigratorTest.class, "001-papers.sql");
        assertEquals(1, change.getNumber());
        assertEquals("papers", change.getName());
        assertEquals(1, migrator(new SchemaChange[] { change }).migrate());
        assertEquals("1", found("select count(*) from mig_paper"));
        try {
            SchemaChange.beside(DatabaseMigratorTest.class, "002-none.sql");
            fail("read a file that is not there");
        } catch (IllegalArgumentException e) {
            assert(e.getMessage(), e.getMessage().indexOf("002-none.sql") >= 0);
        }
        try {
            SchemaChange.beside(DatabaseMigratorTest.class, "papers.sql");
            fail("took a name without a number");
        } catch (IllegalArgumentException expected) {
        }
    }
}
