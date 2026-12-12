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
package org.openpress.log;

import java.io.File;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.io.Reader;

import junit.framework.TestCase;

/**
 * Removing the logs of days long past (note doc/housekeeping.txt,
 * HOUSE-1, 3.1).  The program is etc/old-logs.
 */
public class OldLogsTest extends TestCase {

    private static final long DAY = 24L * 60 * 60 * 1000;

    private File place;

    public OldLogsTest(String name) {
        super(name);
    }

    protected void setUp() {
        place = new File(System.getProperty("java.io.tmpdir"),
                         "logs" + System.currentTimeMillis());
        assert(place.mkdir());
    }

    protected void tearDown() {
        String[] left = place.list();
        for (int i = 0; left != null && i < left.length; i++) {
            new File(place, left[i]).delete();
        }
        place.delete();
    }

    /** A file last written so many days ago. */
    private void file(String name, int days) throws Exception {
        File file = new File(place, name);
        FileWriter writer = new FileWriter(file);
        writer.write("a line\n");
        writer.close();
        assert(file.setLastModified(System.currentTimeMillis()
                                    - days * DAY));
    }

    private String run(String arguments) throws Exception {
        Process program = Runtime.getRuntime().exec(new String[] {
                "/bin/sh", "-c", "/bin/sh "
                + System.getProperty("module.directory") + "/etc/old-logs "
                + arguments + " 2>&1; echo status $?" });
        program.getOutputStream().close();
        Reader reader = new InputStreamReader(program.getInputStream());
        StringBuffer said = new StringBuffer();
        for (int c = reader.read(); c >= 0; c = reader.read()) {
            said.append((char) c);
        }
        program.waitFor();
        return said.toString();
    }

    private boolean has(String name) {
        return new File(place, name).exists();
    }

    /** 3.1 */
    public void testADaysLogOlderThanSoManyDaysIsRemoved() throws Exception {
        file("web.1999-11-01.log", 63);
        file("mail.1999-11-01.log", 63);
        file("web.1999-12-05.log", 58);
        file("web.2000-01-31.log", 0);
        // Not a day's log, however old.
        file("mail.out", 400);
        file("cron.log", 400);
        file("web.1999-11-01.log.kept", 400);
        assertEquals("status 0\n", run(place.getPath() + " 60"));
        assert(!has("web.1999-11-01.log"));
        assert(!has("mail.1999-11-01.log"));
        assert(has("web.1999-12-05.log"));
        assert(has("web.2000-01-31.log"));
        assert(has("mail.out"));
        assert(has("cron.log"));
        assert(has("web.1999-11-01.log.kept"));
    }

    /** It will not guess what to remove. */
    public void testItRefusesWhatItWasNotTold() throws Exception {
        file("web.1999-11-01.log", 63);
        assert(run(place.getPath()).endsWith("status 1\n"));
        assert(run(place.getPath() + " soon").endsWith("status 1\n"));
        assert(run("/no/such/place 60").endsWith("status 1\n"));
        assert(has("web.1999-11-01.log"));
    }
}
