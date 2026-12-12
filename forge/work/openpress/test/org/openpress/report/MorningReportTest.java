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
package org.openpress.report;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;

import junit.framework.TestCase;

import org.openpress.work.Scratch;

/**
 * The morning report (note doc/watching.txt, WATCH-1, 2).  The
 * program is etc/morning-report; the letter is handed to cat, so
 * that it is what the program prints.
 */
public class MorningReportTest extends TestCase {

    private static final String COPIED = "2000-01-31 02:17:40 done:"
            + " openpress dumped and restored into openpress_standby;"
            + " 40 files in the copy of the store, 2 of them new\n";

    /** A program that runs wherever the tests do. */
    private static final String RUNNING = "The system log:/sbin/syslogd";

    private Scratch scratch;
    private File place;
    private File last;
    private String letter;

    public MorningReportTest(String name) {
        super(name);
    }

    /** A night's copy was made; nothing is in the database. */
    protected void setUp() {
        try {
            scratch = new Scratch();
            place = new File(System.getProperty("java.io.tmpdir"),
                             "report" + System.currentTimeMillis());
            assert(place.mkdir());
            last = new File(place, "last");
            write(last, COPIED);
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            String[] within = place.list();
            for (int i = 0; within != null && i < within.length; i++) {
                new File(place, within[i]).delete();
            }
            place.delete();
            scratch.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private static void write(File file, String text) throws IOException {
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

    /** Runs the program; what it printed is in letter. */
    private int report(String database, String programs, int full,
                       String mailer) throws Exception {
        String module = System.getProperty("module.directory");
        File settings = new File(place, "settings");
        write(settings, "DATABASE=" + database + "\n"
                + "PGUSER=openpress\nPGHOST=127.0.0.1\n"
                + "STATEMENTS=" + module
                + "/src/org/openpress/work/works.sql\n"
                + "BACKUPS=" + place.getPath() + "\n"
                + "HOURS=26\n"
                + "FULL=" + full + "\n"
                + "PROGRAMS='" + programs + "'\n"
                + "TO=root\n"
                + "MAILER=" + mailer + "\n");
        Process program = Runtime.getRuntime().exec(new String[] {
                "/bin/sh", "-c", "/bin/sh " + module + "/etc/morning-report "
                + settings.getPath() + " 2>&1" });
        program.getOutputStream().close();
        letter = read(new InputStreamReader(program.getInputStream()));
        return program.waitFor();
    }

    /** On the scratch database, with nothing amiss on the machine. */
    private int report() throws Exception {
        return report("openpress_test", RUNNING, 100, "cat");
    }

    private void assertSays(String words) {
        assert("not said: " + words + "\nin:\n" + letter,
               letter.indexOf(words) >= 0);
    }

    private void assertSubject(String verdict) {
        int at = letter.indexOf("Subject: Open Press on ");
        assert(letter, at > 0);
        String subject = letter.substring(at, letter.indexOf('\n', at));
        assert(subject, subject.endsWith(": " + verdict));
    }

    /** 2.2: for Pine. */
    private void assertInShortLines() {
        int from = 0;
        for (int end = letter.indexOf('\n'); end >= 0;
                end = letter.indexOf('\n', from)) {
            assert("a line of " + (end - from) + ":\n" + letter,
                   end - from <= 72);
            from = end + 1;
        }
    }

    /** 2.2 to 2.9 */
    public void testOnAGoodMorningTheSubjectSaysThatAllIsWell()
            throws Exception {
        assertEquals(0, report());
        assert(letter, letter.startsWith("To: root\nSubject: Open Press on "));
        assertSubject("all is well");
        assertSays("\n\nOpen Press on ");
        assertSays("\nAll is well.\n");
        assert(letter, letter.indexOf("Wants looking at") < 0);
        assertSays("\nThe night's copy\n  2000-01-31 02:17:40 done: openpress"
                   + " dumped");
        assertSays("\nThe work queue\n  waiting: 0 claimed: 0 failed: 0"
                   + " done: 0");
        assertSays("\nThe record\n  Every work's state is the one its"
                   + " history ends in.\n");
        assertSays("\nThe disks\n  /: ");
        assertSays("\nThe programs\n  The system log: running\n");
        assertInShortLines();
    }

    /** 2.6 */
    public void testAFailedJobAndOneToBeTriedAgainWantLookingAt()
            throws Exception {
        scratch.run("insert into job (queue, content_type, body, state,"
                + " attempts, trouble, finished_at) values ('mail',"
                + " 'text/plain', 'a letter', 'failed', 5, 'The relay"
                + " refused us:\n550 no such user here, and it said so at"
                + " some length the fifth time as the first', 'now')");
        scratch.run("insert into job (queue, content_type, body, state,"
                + " attempts, trouble) values ('typeset', 'text/plain',"
                + " 'a paper', 'waiting', 1, 'no room')");
        scratch.run("insert into job (queue, content_type, body, state,"
                + " attempts, finished_at) values ('mail', 'text/plain',"
                + " 'another letter', 'done', 0, 'now')");
        String failed = scratch.found("select sequence from job where"
                                      + " state = 'failed'");
        assertEquals(0, report());
        assertSubject("2 things want looking at");
        assertSays("\nWants looking at:\n\n  * Jobs have failed and wait for"
                   + " a person: 1.\n  * Jobs wait to be tried again after"
                   + " an attempt that failed: 1.\n");
        assertSays("  waiting: 1 claimed: 0 failed: 1 done: 1");
        assertSays("\n  job " + failed + ", mail, attempts 5: The relay"
                   + " refused us: 550 no such user");
        assertInShortLines();
    }

    /** 2.7 */
    public void testAWorkWhoseStateIsNotItsHistorysWantsLookingAt()
            throws Exception {
        scratch.run("insert into op_work (work_no, handle, state)"
                    + " values (7, '1999.1/0007', 'published')");
        scratch.run("insert into op_work_event (work_no, event, state,"
                    + " happened_at) values (7, 'submitted', 'submitted',"
                    + " 'now')");
        // One whose state is its history's.
        scratch.run("insert into op_work (work_no, handle, state)"
                    + " values (8, '1999.1/0008', 'submitted')");
        scratch.run("insert into op_work_event (work_no, event, state,"
                    + " happened_at) values (8, 'submitted', 'submitted',"
                    + " 'now')");
        assertEquals(0, report());
        assertSubject("1 thing wants looking at");
        assertSays("\n  * Works whose state is not the one their history"
                   + " ends in: 1.\n");
        assertSays("\nThe record\n  The state kept is not the one the"
                   + " history ends in:\n  1999.1/0007\n");
        assert(letter, letter.indexOf("1999.1/0008") < 0);
    }

    /** 2.5 */
    public void testANightWithoutACopyWantsLookingAt() throws Exception {
        long hour = 60L * 60 * 1000;
        assert(last.setLastModified(System.currentTimeMillis() - 25 * hour));
        assertEquals(0, report());
        assertSubject("all is well");
        assert(last.setLastModified(System.currentTimeMillis() - 27 * hour));
        assertEquals(0, report());
        assertSubject("1 thing wants looking at");
        assertSays("\n  * The night's copy was not made: the last is more"
                   + " than 26 hours old.\n");
        assertSays("\nThe night's copy\n  2000-01-31 02:17:40 done:");
        assert(last.delete());
        assertEquals(0, report());
        assertSubject("1 thing wants looking at");
        assertSays("\n  * No copy has ever been made: there is no ");
        assertInShortLines();
    }

    /** 2.8, 2.9 */
    public void testAProgramNotRunningAndAFullDiskWantLookingAt()
            throws Exception {
        assertEquals(0, report("openpress_test", RUNNING
                + "\nThe typesetter:Program /no/such/wiring", 0, "cat"));
        assertSays("\n  * The typesetter is not running.\n");
        assertSays("\nThe programs\n  The system log: running\n"
                   + "  The typesetter: NOT RUNNING\n");
        assertSays("\n  * The disk at / is ");
        assertSays(" per cent full.\n");
    }

    /** 2.10 */
    public void testWhenTheDatabaseDoesNotAnswerTheLetterStillGoes()
            throws Exception {
        assertEquals(0, report("no_such_database", RUNNING, 100, "cat"));
        assertSubject("1 thing wants looking at");
        assertSays("\n  * The database no_such_database does not answer.\n");
        assertSays("\nThe work queue\n  could not be asked\n");
        assertSays("\nThe record\n  could not be asked\n");
        assertSays("\nThe programs\n  The system log: running\n");
    }

    /** 2.11 */
    public void testALetterThatCannotBeHandedOverIsSaidAloud()
            throws Exception {
        assertEquals(1, report("openpress_test", RUNNING, 100,
                               "/no/such/mailer"));
        assertSays("morning-report: the letter could not be handed to"
                   + " /no/such/mailer");
    }
}
