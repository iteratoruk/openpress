/*
 * iterator-container: makes the parts of a program and joins them up.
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
package com.iterator.container;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

import junit.framework.TestCase;

/**
 * Section numbers are those of the note doc/container.txt.
 */
public class ProgramTest extends TestCase {

    private File directory;
    private File wiring;
    private File stopFile;
    private Thread running;
    private String trouble;

    public ProgramTest(String name) {
        super(name);
    }

    protected void setUp() {
        directory = new File("/tmp/program-test-"
                             + System.currentTimeMillis());
        directory.mkdir();
        wiring = new File(directory, "wiring");
        stopFile = new File(directory, "stop");
    }

    protected void tearDown() {
        try {
            if (running != null && running.isAlive()) {
                new FileWriter(stopFile).close();
                running.join(20000);
            }
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
        String[] files = directory.list();
        for (int i = 0; i < files.length; i++) {
            new File(directory, files[i]).delete();
        }
        directory.delete();
    }

    private void write(File file, String text) throws IOException {
        FileWriter writer = new FileWriter(file);
        writer.write(text);
        writer.close();
    }

    private void writeWiring() throws IOException {
        write(wiring, "// A program of one component.\n"
              + "{ marker: { class: \"com.iterator.container.Marker\",\n"
              + "            args: [\"" + directory.getPath() + "/marker\"],\n"
              + "            start: \"start\", stop: \"stop\" } }\n");
    }

    private void start() {
        final Program program = new Program(wiring, stopFile, 200);
        running = new Thread() {
            public void run() {
                try {
                    program.run();
                } catch (RuntimeException e) {
                    trouble = e.toString();
                }
            }
        };
        running.start();
    }

    private boolean appears(String file) throws InterruptedException {
        File wanted = new File(directory, file);
        long limit = System.currentTimeMillis() + 20000;
        while (!wanted.exists() && System.currentTimeMillis() < limit) {
            Thread.sleep(100);
        }
        return wanted.exists();
    }

    /** 6.1, 6.2 */
    public void testItRunsItsWiringUntilTheStopFileAppears()
            throws Exception {
        writeWiring();
        start();
        assert("not started", appears("marker.started"));
        Thread.sleep(1000);
        assert("ended of itself: " + trouble, running.isAlive());
        assert(!new File(directory, "marker.stopped").exists());

        write(stopFile, "");
        running.join(20000);

        assert("did not end", !running.isAlive());
        assert(new File(directory, "marker.stopped").exists());
        assert("the stop file is still there", !stopFile.exists());
        assert(trouble, trouble == null);
    }

    /** 6.2 */
    public void testAStopFileLeftFromBeforeIsRemovedAtTheStart()
            throws Exception {
        writeWiring();
        write(stopFile, "");
        start();

        assert("not started", appears("marker.started"));
        Thread.sleep(1000);
        assert("ended of itself: " + trouble, running.isAlive());
    }

    /** 6.3 */
    public void testAWiringThatCannotBeReadIsReportedWithItsFile()
            throws Exception {
        write(wiring, "{ marker: }");
        try {
            new Program(wiring, stopFile, 200).run();
            fail("ran");
        } catch (WiringException e) {
            assertEquals(wiring.getPath() + ": character 11: a value was"
                         + " expected", e.getMessage());
        }
        try {
            new Program(new File(directory, "absent"), stopFile, 200).run();
            fail("ran");
        } catch (WiringException e) {
            assert(e.getMessage(), e.getMessage().startsWith(
                    directory.getPath() + "/absent: "));
        }
    }

    /** 6.3 */
    public void testAMistakeInTheWiringIsReportedWithItsFile()
            throws Exception {
        write(wiring, "{ marker: { class: \"no.Such\" } }");
        try {
            new Program(wiring, stopFile, 200).run();
            fail("ran");
        } catch (WiringException e) {
            assertEquals(wiring.getPath() + ": component marker: there is no"
                         + " class no.Such", e.getMessage());
        }
    }
}
