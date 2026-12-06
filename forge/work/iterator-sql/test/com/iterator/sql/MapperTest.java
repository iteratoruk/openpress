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
import java.util.Date;
import java.util.List;

import junit.framework.TestCase;

import com.iterator.bind.Binder;

/**
 * Running statements against the scratch database.  Section numbers
 * are those of the note doc/sql-3.txt.
 */
public class MapperTest extends TestCase {

    private static final String STATEMENTS =
        "-- name: insert\n"
        + "insert into sql_manuscript\n"
        + "       (id, title, received_on, pages, accepted, surname,\n"
        + "        seen_at)\n"
        + "values (:id, :title, :receivedOn, :pages, :accepted,\n"
        + "        :corresponding.surname, :seenAt);\n"
        + "\n"
        + "-- name: retitle\n"
        + "update sql_manuscript set title = :title where id >= :id;\n"
        + "\n"
        + "-- name: all\n"
        + "select id, title, received_on, pages, accepted, seen_at\n"
        + "  from sql_manuscript order by id;\n"
        + "\n"
        + "-- name: from\n"
        + "select id, title from sql_manuscript\n"
        + " where id >= :id order by id desc;\n"
        + "\n"
        + "-- name: surnames\n"
        + "select id, surname from sql_manuscript;\n"
        + "\n"
        + "-- name: surnameAsPages\n"
        + "select id, surname as pages from sql_manuscript order by id;\n"
        + "\n"
        + "-- name: broken\n"
        + "select id from sql_manuscripts;\n";

    /** 31 January 2000, 12:34:56.78 at Greenwich. */
    private static final Timestamp SEEN = new Timestamp(949322096780L);

    /** 31 January 2000 at Greenwich. */
    private static final Date RECEIVED = new Date(949276800000L);

    private Connection connection;
    private Mapper mapper;

    public MapperTest(String name) {
        super(name);
    }

    // JUnit 2 declares setUp and tearDown without a throws clause.
    protected void setUp() {
        try {
            Class.forName("postgresql.Driver");
            connection = DriverManager.getConnection(
                    "jdbc:postgresql://127.0.0.1/openpress_test",
                    "openpress", "password");
            dropTable();
            run("create table sql_manuscript (id int4, title text,"
                + " received_on date, pages int4, accepted bool,"
                + " surname text, seen_at datetime)");
            mapper = new Mapper(
                    new StatementFile(new StringReader(STATEMENTS)),
                    new Binder(PostgresConverters.registry()));
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            dropTable();
            connection.close();
        } catch (SQLException e) {
            throw new RuntimeException(e.toString());
        }
    }

    private void dropTable() throws SQLException {
        try {
            run("drop table sql_manuscript");
        } catch (SQLException thereWasNone) {
        }
    }

    private void run(String sql) throws SQLException {
        Statement statement = connection.createStatement();
        try {
            statement.executeUpdate(sql);
        } finally {
            statement.close();
        }
    }

    /** What plain JDBC finds in the first column of the first row. */
    private String found(String sql) throws SQLException {
        Statement statement = connection.createStatement();
        try {
            ResultSet rows = statement.executeQuery(sql);
            return rows.next() ? rows.getString(1) : "no row";
        } finally {
            statement.close();
        }
    }

    private Manuscript manuscript(int id, String title) {
        Manuscript manuscript = new Manuscript();
        manuscript.setId(id);
        manuscript.setTitle(title);
        return manuscript;
    }

    /** 3.2, 3.3 */
    public void testAnUpdateTakesItsValuesFromTheBean() throws Exception {
        Manuscript manuscript = manuscript(7, "On the Motion of Small Particles");
        manuscript.setReceivedOn(RECEIVED);
        manuscript.setPages(new Integer(12));
        manuscript.setAccepted(true);
        manuscript.setCorresponding(new Author());
        manuscript.getCorresponding().setSurname("O'Brien");

        int rows = mapper.update(connection, "insert", manuscript);

        assertEquals(1, rows);
        assertEquals("1", found("select count(*) from sql_manuscript"
                + " where id = 7 and pages = 12 and accepted"
                + " and received_on = '31 Jan 2000'::date"
                + " and title = 'On the Motion of Small Particles'"
                + " and surname = 'O''Brien'"));
    }

    /** 3.2 */
    public void testAnAbsentValueIsNullInTheDatabase() throws Exception {
        mapper.update(connection, "insert", manuscript(7, null));

        assertEquals("1", found("select count(*) from sql_manuscript"
                + " where title is null and received_on is null"
                + " and pages is null and surname is null"));
    }

    /** 3.3 */
    public void testAnUpdateSaysHowManyRowsItChanged() throws Exception {
        mapper.update(connection, "insert", manuscript(1, "One"));
        mapper.update(connection, "insert", manuscript(2, "Two"));
        mapper.update(connection, "insert", manuscript(3, "Three"));

        assertEquals(2, mapper.update(connection, "retitle",
                                      manuscript(2, "Later")));
        assertEquals(0, mapper.update(connection, "retitle",
                                      manuscript(9, "Never")));
    }

    /** 3.4, 3.5, 3.6 */
    public void testAQueryMakesABeanOfEachRow() throws Exception {
        Manuscript first = manuscript(1, "One");
        first.setReceivedOn(RECEIVED);
        first.setPages(new Integer(12));
        first.setAccepted(true);
        first.setSeenAt(SEEN);
        mapper.update(connection, "insert", first);
        mapper.update(connection, "insert", manuscript(2, "Two"));

        List found = mapper.query(connection, "all", null, Manuscript.class);

        assertEquals(2, found.size());
        Manuscript one = (Manuscript) found.get(0);
        assertEquals(1, one.getId());
        assertEquals("One", one.getTitle());
        assertEquals(RECEIVED, one.getReceivedOn());
        assertEquals(new Integer(12), one.getPages());
        assert(one.isAccepted());
        assertEquals(SEEN, one.getSeenAt());
        Manuscript two = (Manuscript) found.get(1);
        assertEquals(2, two.getId());
        assertEquals(null, two.getReceivedOn());
        assertEquals(null, two.getPages());
        assert(!two.isAccepted());
        assertEquals(null, two.getSeenAt());
    }

    /** 3.2, 3.4 */
    public void testAQueryTakesItsValuesFromABeanToo() throws Exception {
        mapper.update(connection, "insert", manuscript(1, "One"));
        mapper.update(connection, "insert", manuscript(2, "Two"));
        mapper.update(connection, "insert", manuscript(3, "Three"));

        List found = mapper.query(connection, "from", manuscript(2, null),
                                  Manuscript.class);

        assertEquals(2, found.size());
        assertEquals("Three", ((Manuscript) found.get(0)).getTitle());
        assertEquals("Two", ((Manuscript) found.get(1)).getTitle());
    }

    /** 3.7 */
    public void testARowThatCannotBeBoundFailsTheQuery() throws Exception {
        mapper.update(connection, "insert", manuscript(1, "One"));

        try {
            mapper.query(connection, "surnames", null, Manuscript.class);
            fail("a list was returned");
        } catch (MappingException mistake) {
            assert(mistake.getMessage(),
                   mistake.getMessage().indexOf("surnames") >= 0);
            assert(mistake.getMessage(),
                   mistake.getMessage().indexOf("surname ") >= 0);
        }
    }

    /** 3.8, 3.9 */
    public void testWhatJdbcThrowsIsPassedOn() throws Exception {
        try {
            mapper.query(connection, "broken", null, Manuscript.class);
            fail("a list was returned");
        } catch (SQLException passedOn) {
        }
        assertEquals("0", found("select count(*) from sql_manuscript"));
    }

    /** 3.10 */
    public void testAQueryForOneBeanReturnsTheOnlyRow() throws Exception {
        mapper.update(connection, "insert", manuscript(1, "One"));
        mapper.update(connection, "insert", manuscript(2, "Two"));

        Manuscript found = (Manuscript) mapper.queryOne(
                connection, "from", manuscript(2, null), Manuscript.class);

        assertEquals(2, found.getId());
        assertEquals("Two", found.getTitle());
    }

    /** 3.10 */
    public void testAQueryForOneBeanReturnsNullWhereThereIsNoRow()
            throws Exception {
        mapper.update(connection, "insert", manuscript(1, "One"));

        assertEquals(null, mapper.queryOne(connection, "from",
                                           manuscript(2, null),
                                           Manuscript.class));
    }

    /** 3.10 */
    public void testMoreThanOneRowForOneBeanIsAMistake() throws Exception {
        mapper.update(connection, "insert", manuscript(1, "One"));
        mapper.update(connection, "insert", manuscript(2, "Two"));

        try {
            mapper.queryOne(connection, "from", manuscript(1, null),
                            Manuscript.class);
            fail("a bean was returned");
        } catch (MappingException mistake) {
            assert(mistake.getMessage(),
                   mistake.getMessage().indexOf("statement from") >= 0);
        }
    }

    /** 3.10 */
    public void testNoRowAfterTheSecondIsRead() throws Exception {
        mapper.update(connection, "insert", manuscript(1, "One"));
        mapper.update(connection, "insert", manuscript(2, "Two"));
        Manuscript third = manuscript(3, "Three");
        third.setCorresponding(new Author());
        third.getCorresponding().setSurname("cannot be a number of pages");
        mapper.update(connection, "insert", third);

        try {
            mapper.queryOne(connection, "surnameAsPages", null,
                            Manuscript.class);
            fail("a bean was returned");
        } catch (MappingException mistake) {
            // Had the third row been read it would have been refused,
            // and the complaint would be about that.
            assert(mistake.getMessage(),
                   mistake.getMessage().indexOf("more than one row") >= 0);
        }
    }

    private static final String MORE_STATEMENTS =
        "-- name: other.count\n"
        + "select count(*) as id from sql_manuscript;\n"
        + "\n"
        + "-- name: other.all\n"
        + "select id from sql_manuscript;\n";

    /** SQL-2, 3.7 */
    public void testAMapperMayBeMadeFromSeveralStatementFiles()
            throws Exception {
        Mapper both = new Mapper(new StatementFile[] {
                new StatementFile(new StringReader(STATEMENTS)),
                new StatementFile(new StringReader(MORE_STATEMENTS))},
                new Binder(PostgresConverters.registry()));

        both.update(connection, "insert", manuscript(1, "One"));
        Manuscript count = (Manuscript) both.queryOne(connection,
                "other.count", null, Manuscript.class);

        assertEquals(1, count.getId());
    }

    /** SQL-2, 3.7 */
    public void testANameInTwoStatementFilesIsAMistake() throws Exception {
        try {
            new Mapper(new StatementFile[] {
                    new StatementFile(new StringReader(MORE_STATEMENTS)),
                    new StatementFile(new StringReader(
                            "-- name: other.all\nselect 1;\n"))},
                    new Binder(PostgresConverters.registry()));
            fail("the mapper was made");
        } catch (IllegalArgumentException e) {
            assertEquals("the name other.all is used in two statement files",
                         e.getMessage());
        }
    }

    private static final String WIDE =
        "\u0141ukasiewicz \u2014 \u201cna\u00efve\u201d, \u00a35,"
        + " \u65e5\u672c";

    private Manuscript titled(int id, String title) {
        Manuscript manuscript = new Manuscript();
        manuscript.setId(id);
        manuscript.setTitle(title);
        return manuscript;
    }

    /** SQL-7, 3.1, 3.2 */
    public void testTextThatIsNotAsciiComesBackAsItWent() throws Exception {
        mapper.update(connection, "insert", titled(1, WIDE));
        Manuscript read = (Manuscript) mapper.queryOne(connection, "all",
                null, Manuscript.class);
        assertEquals(WIDE, read.getTitle());
    }

    /** SQL-7, 3.4 */
    public void testItIsUtf8InTheDatabase() throws Exception {
        mapper.update(connection, "insert", titled(1, WIDE));
        assertEquals(String.valueOf(WIDE.getBytes("UTF8").length),
                     found("select octet_length(title) from sql_manuscript"));
        // Plain JDBC sees the bytes, each as a character.
        assertEquals(new String(WIDE.getBytes("UTF8"), "ISO8859_1"),
                     found("select title from sql_manuscript"));
    }

    /** SQL-7, 3.3 */
    public void testAsciiIsInTheDatabaseAsItIs() throws Exception {
        mapper.update(connection, "insert", titled(1, "It's 100% plain ~"));
        assertEquals("It's 100% plain ~",
                     found("select title from sql_manuscript"));
    }

    /** SQL-7, 3.5 */
    public void testBytesThatAreNoUtf8DoNotFailAQuery() throws Exception {
        run("insert into sql_manuscript (id, title) values (1, 'caf\u00e9"
            + " cr\u00e8me')");
        Manuscript read = (Manuscript) mapper.queryOne(connection, "from",
                titled(1, null), Manuscript.class);
        assert(read.getTitle(), read.getTitle().startsWith("caf"));
    }

    /** SQL-7, 3.6 */
    public void testOnlyAnEncodingThatKeepsEveryByteWillDo()
            throws Exception {
        assert(Mapper.keepsBytes("ISO8859_1"));
        assert(Mapper.keepsBytes(null));
        assert("UTF8", !Mapper.keepsBytes("UTF8"));
        assert("ASCII", !Mapper.keepsBytes("ASCII"));
        assert("no such encoding", !Mapper.keepsBytes("Iterator-1"));
    }
}
