/*
 * iterator-commons: logging, I/O, string and type conversion, configuration.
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
package com.iterator.commons.log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Date;
import java.util.TimeZone;

import junit.framework.TestCase;

/**
 * Section numbers are those of the note doc/log.txt.
 */
public class DailyFileTest extends TestCase {

    /** 31 January 2000, 12:34:56.789 at Greenwich. */
    private static final long NOON = 949322096789L;
    private static final long HOUR = 3600000L;

    private File directory;
    private DailyFile daily;

    public DailyFileTest(String name) {
        super(name);
    }

    protected void setUp() {
        directory = new File("/tmp/daily-file-test-"
                             + System.currentTimeMillis());
        directory.mkdir();
        daily = new DailyFile(directory, "mail-worker",
                              TimeZone.getTimeZone("GMT"));
    }

    protected void tearDown() {
        daily.close();
        String[] files = directory.list();
        for (int i = 0; i < files.length; i++) {
            new File(directory, files[i]).delete();
        }
        directory.delete();
    }

    private static LogEntry entry(long time, Level level, String message,
                                  Throwable thrown) {
        return new LogEntry(new Date(time), level, "queue.mail", message,
                            thrown);
    }

    private String contents(String file) throws IOException {
        BufferedReader lines = new BufferedReader(
                new FileReader(new File(directory, file)));
        try {
            StringBuffer contents = new StringBuffer();
            for (String line = lines.readLine(); line != null;
                    line = lines.readLine()) {
                contents.append(line).append('\n');
            }
            return contents.toString();
        } finally {
            lines.close();
        }
    }

    /** 4.1, 4.3, 4.4 */
    public void testAnEntryIsALineInTheFileOfItsDay() throws IOException {
        daily.write(entry(NOON, Level.ERROR, "no route to host", null));
        daily.write(entry(NOON + 1211, Level.WARNING, "slow", null));
        daily.write(entry(NOON + 2000, Level.INFO, "sent", null));
        daily.write(entry(NOON + 3000, Level.DEBUG, "idle", null));

        // Read while the daily file is still open.
        assertEquals(
                "2000-01-31 12:34:56.789 ERROR   queue.mail no route to host\n"
                + "2000-01-31 12:34:58.000 WARNING queue.mail slow\n"
                + "2000-01-31 12:34:58.789 INFO    queue.mail sent\n"
                + "2000-01-31 12:34:59.789 DEBUG   queue.mail idle\n",
                contents("mail-worker.2000-01-31.log"));
    }

    /** 4.1 */
    public void testAnEntryOfTheNextDayGoesToTheNextFile()
            throws IOException {
        daily.write(entry(NOON, Level.INFO, "before midnight", null));
        daily.write(entry(NOON + 12 * HOUR, Level.INFO, "after", null));
        daily.write(entry(NOON + 13 * HOUR, Level.INFO, "later", null));

        assertEquals("2000-01-31 12:34:56.789 INFO    queue.mail before"
                     + " midnight\n", contents("mail-worker.2000-01-31.log"));
        assertEquals("2000-02-01 00:34:56.789 INFO    queue.mail after\n"
                     + "2000-02-01 01:34:56.789 INFO    queue.mail later\n",
                     contents("mail-worker.2000-02-01.log"));
    }

    /** 4.1 */
    public void testTheDayIsThatOfTheZone() throws IOException {
        DailyFile inTokyo = new DailyFile(directory, "tokyo",
                                          TimeZone.getTimeZone("Asia/Tokyo"));
        try {
            inTokyo.write(entry(NOON + 3 * HOUR, Level.INFO, "x", null));
        } finally {
            inTokyo.close();
        }

        assertEquals("2000-02-01 00:34:56.789 INFO    queue.mail x\n",
                     contents("tokyo.2000-02-01.log"));
    }

    /** 4.2 */
    public void testWhatIsInTheFileAlreadyIsKept() throws IOException {
        FileWriter earlier = new FileWriter(
                new File(directory, "mail-worker.2000-01-31.log"));
        earlier.write("from the run before\n");
        earlier.close();

        daily.write(entry(NOON, Level.INFO, "started", null));

        assertEquals("from the run before\n"
                     + "2000-01-31 12:34:56.789 INFO    queue.mail started\n",
                     contents("mail-worker.2000-01-31.log"));
    }

    /** 4.3 */
    public void testWhatWasThrownFollowsWithItsStackTrace()
            throws IOException {
        daily.write(entry(NOON, Level.ERROR, "could not send",
                          new IOException("no route to host")));
        daily.write(entry(NOON, Level.INFO, "next", null));

        String contents = contents("mail-worker.2000-01-31.log");
        assert(contents, contents.startsWith(
                "2000-01-31 12:34:56.789 ERROR   queue.mail could not send\n"
                + "java.io.IOException: no route to host\n"
                + "\tat com.iterator.commons.log.DailyFileTest."
                + "testWhatWasThrownFollowsWithItsStackTrace("));
        assert(contents, contents.endsWith(
                "\n2000-01-31 12:34:56.789 INFO    queue.mail next\n"));
    }

    /** 3.5 */
    public void testADirectoryThatIsNotThereIsAFailureToWrite() {
        DailyFile nowhere = new DailyFile(new File(directory, "absent"),
                                          "x", TimeZone.getTimeZone("GMT"));
        try {
            nowhere.write(entry(NOON, Level.INFO, "x", null));
            fail("written");
        } catch (IOException expected) {
        }
    }
}
