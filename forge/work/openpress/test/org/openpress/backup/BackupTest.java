/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 Open Press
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
package org.openpress.backup;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import junit.framework.TestCase;

import org.openpress.journal.Journals;
import org.openpress.work.Scratch;

/**
 * The night's copy of the database and of the file store (note
 * doc/backup.txt, BACKUP-1).  The program is etc/backup, run here
 * on the scratch database and file store with a standby and a
 * directory of copies of its own.
 */
public class BackupTest extends TestCase {

    private static final String STANDBY = "openpress_test_standby";

    private Scratch scratch;
    private File place;
    private File backups;
    private String said;

    public BackupTest(String name) {
        super(name);
    }

    /** One journal in the database and one file in the store. */
    protected void setUp() {
        try {
            scratch = new Scratch();
            new Journals(scratch.database()).found("stubbs",
                                                   "The Stubbs Review");
            place = new File(System.getProperty("java.io.tmpdir"),
                             "backup" + System.currentTimeMillis());
            assert(place.mkdir());
            backups = new File(place, "copies");
            write(stored("works/0001/1/paper.tex"), "\\documentclass\n");
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            remove(place);
            scratch.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private static void remove(File file) {
        String[] within = file.list();
        for (int i = 0; within != null && i < within.length; i++) {
            remove(new File(file, within[i]));
        }
        file.delete();
    }

    private File stored(String name) {
        return new File(scratch.root(), name);
    }

    private File copied(String name) {
        return new File(new File(backups, "store"), name);
    }

    private static void write(File file, String text) throws IOException {
        file.getParentFile().mkdirs();
        FileWriter writer = new FileWriter(file);
        writer.write(text);
        writer.close();
    }

    private static String read(Reader reader) throws IOException {
        StringBuffer text = new StringBuffer();
        char[] some = new char[4096];
        for (int n = reader.read(some); n >= 0; n = reader.read(some)) {
            text.append(some, 0, n);
        }
        reader.close();
        return text.toString();
    }

    /** Runs the program; what it printed is in said. */
    private int backup(String database, int nights) throws Exception {
        File settings = new File(place, "settings");
        write(settings, "DATABASE=" + database + "\n"
                + "STANDBY=" + STANDBY + "\n"
                + "PGUSER=openpress\nPGHOST=127.0.0.1\n"
                + "STORE=" + scratch.root().getPath() + "\n"
                + "BACKUPS=" + backups.getPath() + "\n"
                + "NIGHTS=" + nights + "\n"
                + "TAG=openpress-backup-test\n");
        Process program = Runtime.getRuntime().exec(new String[] {
                "/bin/sh", "-c", "/bin/sh "
                + System.getProperty("module.directory") + "/etc/backup "
                + settings.getPath() + " 2>&1" });
        program.getOutputStream().close();
        said = read(new InputStreamReader(program.getInputStream()));
        return program.waitFor();
    }

    /** The names of the dumps that are kept, in order. */
    private String[] dumps() {
        String[] names = new File(backups, "dumps").list();
        if (names == null) {
            return new String[0];
        }
        java.util.Arrays.sort(names);
        return names;
    }

    /** The first value of the first row a query finds in the standby. */
    private String inStandby(String query) throws Exception {
        Class.forName("postgresql.Driver");
        Connection connection = DriverManager.getConnection(
                "jdbc:postgresql://127.0.0.1/" + STANDBY, "openpress",
                "password");
        try {
            Statement statement = connection.createStatement();
            ResultSet rows = statement.executeQuery(query);
            return rows.next() ? rows.getString(1) : null;
        } finally {
            connection.close();
        }
    }

    /** 2.2 to 2.5, 3.1 */
    public void testANightsCopyIsADumpThatRestoredAndTheStore()
            throws Exception {
        assertEquals(said, 0, backup("openpress_test", 14));
        assertEquals("", said);
        // One dump, of today, compressed.
        assertEquals(1, dumps().length);
        assert(dumps()[0], dumps()[0].startsWith("openpress_test.")
                           && dumps()[0].endsWith(".sql.gz"));
        assertEquals("openpress_test.2000-01-31.sql.gz".length(),
                     dumps()[0].length());
        assert(new File(new File(backups, "dumps"), dumps()[0]).length()
               > 1000);
        // The standby is the database.
        assertEquals("The Stubbs Review", inStandby(
                "select title from op_journal where code = 'stubbs'"));
        // The store is copied.
        assertEquals("\\documentclass\n", read(new FileReader(
                copied("works/0001/1/paper.tex"))));
        // And it is written down that it was done.
        String last = read(new FileReader(new File(backups, "last")));
        assert(last, last.indexOf("done") >= 0);
        assert(last, last.indexOf("1 file") >= 0);
    }

    /** 2.4 */
    public void testOnlySoManyNightsAreKept() throws Exception {
        write(new File(backups, "dumps/openpress_test.1999-12-01.sql.gz"),
              "old");
        write(new File(backups, "dumps/openpress_test.1999-12-02.sql.gz"),
              "old");
        write(new File(backups, "dumps/openpress_test.1999-12-03.sql.gz"),
              "old");
        assertEquals(said, 0, backup("openpress_test", 2));
        assertEquals(2, dumps().length);
        assertEquals("openpress_test.1999-12-03.sql.gz", dumps()[0]);
        // A second run in a day replaces the first.
        assertEquals(said, 0, backup("openpress_test", 2));
        assertEquals(2, dumps().length);
        assertEquals("openpress_test.1999-12-03.sql.gz", dumps()[0]);
    }

    /** 2.5, 2.6 */
    public void testWhatIsNewIsAddedAndNothingIsTakenFromTheCopy()
            throws Exception {
        assertEquals(said, 0, backup("openpress_test", 14));
        write(stored("works/0001/2/paper.tex"), "\\documentclass % 2\n");
        // A file the store is still writing is no part of the copy.
        write(stored("works/0001/2/figure.eps.partial"), "%!PS");
        // And the store loses a file.
        assert(stored("works/0001/1/paper.tex").delete());
        assertEquals(said, 0, backup("openpress_test", 14));
        assertEquals("\\documentclass % 2\n", read(new FileReader(
                copied("works/0001/2/paper.tex"))));
        assert(!copied("works/0001/2/figure.eps.partial").exists());
        assertEquals("\\documentclass\n", read(new FileReader(
                copied("works/0001/1/paper.tex"))));
    }

    /** 3.2 */
    public void testADatabaseThatCannotBeDumpedIsSaidAloud()
            throws Exception {
        assertEquals(1, backup("no_such_database", 14));
        assert(said, said.indexOf("the database no_such_database could"
                                  + " not be dumped") >= 0);
        assertEquals(0, dumps().length);
        assert(!new File(backups, "last").exists());
        // Nothing further was done.
        assert(!copied("works/0001/1/paper.tex").exists());
    }

    /** 2.5, 2.6, 3.2 */
    public void testAFileOfAnotherLengthInTheCopyIsSaidAloudAndLeft()
            throws Exception {
        write(copied("works/0001/1/paper.tex"), "\\doc");
        assertEquals(1, backup("openpress_test", 14));
        assert(said, said.indexOf("works/0001/1/paper.tex") >= 0);
        assert(said, said.indexOf("is not in the copy as it is in the"
                                  + " store") >= 0);
        assertEquals("\\doc", read(new FileReader(
                copied("works/0001/1/paper.tex"))));
        assert(!new File(backups, "last").exists());
    }
}
