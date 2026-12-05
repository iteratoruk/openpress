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

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

import junit.framework.TestCase;

/**
 * One thing done by one component of a wiring: section 6.5 of the
 * note doc/container.txt.
 */
public class CommandTest extends TestCase {

    private File directory;
    private File wiring;

    public CommandTest(String name) {
        super(name);
    }

    protected void setUp() {
        directory = new File("/tmp/command-test-"
                             + System.currentTimeMillis());
        directory.mkdir();
        wiring = new File(directory, "wiring");
    }

    protected void tearDown() {
        String[] files = directory.list();
        for (int i = 0; i < files.length; i++) {
            new File(directory, files[i]).delete();
        }
        directory.delete();
    }

    private void writeWiring(String markerPath) throws IOException {
        FileWriter writer = new FileWriter(wiring);
        writer.write("{ marker: { class: \"com.iterator.container.Marker\",\n"
              + "            args: [\"" + markerPath + "\"],\n"
              + "            start: \"start\", stop: \"stop\" },\n"
              + "  other: { class: \"com.iterator.container.Marker\",\n"
              + "           args: [\"" + directory.getPath() + "/other\"],\n"
              + "           start: \"start\" } }\n");
        writer.close();
    }

    private boolean exists(String file) {
        return new File(directory, file).exists();
    }

    public void testTheMethodIsCalledAndNothingIsStarted() throws Exception {
        writeWiring(directory.getPath() + "/marker");
        new Command(wiring, "marker", "stop").run();
        assert("not called", exists("marker.stopped"));
        assert("the component was started", !exists("marker.started"));
        assert("another component was started", !exists("other.started"));
    }

    private void assertFails(String component, String method, String saying)
            throws Exception {
        try {
            new Command(wiring, component, method).run();
            fail("ran");
        } catch (WiringException e) {
            assert(e.getMessage(), e.getMessage().indexOf(saying) >= 0);
            assert(e.getMessage(),
                   e.getMessage().startsWith(wiring.getPath() + ": "));
        }
    }

    public void testAComponentOrMethodThatIsNotThere() throws Exception {
        writeWiring(directory.getPath() + "/marker");
        assertFails("nobody", "stop", "nobody");
        assertFails("marker", "explode", "explode");
    }

    public void testAMethodThatThrowsIsReported() throws Exception {
        writeWiring(directory.getPath() + "/no/such/directory/marker");
        assertFails("marker", "stop", "no/such/directory");
    }

    public void testAWiringThatCannotBeMade() throws Exception {
        try {
            new Command(wiring, "marker", "stop").run();
            fail("ran without a wiring");
        } catch (WiringException e) {
            assert(e.getMessage(),
                   e.getMessage().startsWith(wiring.getPath() + ": "));
        }
    }

    /** 6.5: texts after the method are its arguments. */
    public void testTextsAreTheArguments() throws Exception {
        writeWiring(directory.getPath() + "/marker");
        new Command(wiring, "marker", "note",
                    new String[] { "said", "The Stubbs Review" }).run();
        BufferedReader in = new BufferedReader(
                new FileReader(new File(directory, "marker.said")));
        assertEquals("The Stubbs Review", in.readLine());
        in.close();
    }

    /** 6.5: a method must take as many texts as are given. */
    public void testAMethodOfAnotherNumberOfArguments() throws Exception {
        writeWiring(directory.getPath() + "/marker");
        try {
            new Command(wiring, "marker", "note",
                        new String[] { "said" }).run();
            fail("ran");
        } catch (WiringException e) {
            assert(e.getMessage(), e.getMessage().indexOf("note") >= 0);
        }
        try {
            new Command(wiring, "marker", "stop",
                        new String[] { "now" }).run();
            fail("ran");
        } catch (WiringException e) {
            assert(e.getMessage(), e.getMessage().indexOf("stop") >= 0);
        }
    }
}
