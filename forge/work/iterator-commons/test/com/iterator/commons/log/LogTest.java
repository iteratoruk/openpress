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

import java.io.IOException;

import junit.framework.TestCase;

/**
 * Section numbers are those of the note doc/log.txt.
 */
public class LogTest extends TestCase {

    private MemoryDestination kept = new MemoryDestination();

    public LogTest(String name) {
        super(name);
    }

    private Log log(Level threshold) {
        return new Log("queue.mail", threshold, new Destination[] {kept});
    }

    /** 3.2 */
    public void testAnEntryGoesToEveryDestination() {
        MemoryDestination second = new MemoryDestination();
        Log log = new Log("queue.mail", Level.DEBUG,
                          new Destination[] {kept, second});

        log.info("started");

        assertEquals("INFO queue.mail started\n", kept.toString());
        assertEquals("INFO queue.mail started\n", second.toString());
    }

    /** 3.2 */
    public void testThereIsAMethodForEachLevel() {
        Log log = log(Level.DEBUG);
        Exception thrown = new IOException("no route to host");

        log.error("e");
        log.error("et", thrown);
        log.warning("w");
        log.warning("wt", thrown);
        log.info("i");
        log.debug("d");

        assertEquals("ERROR queue.mail e\n"
                + "ERROR queue.mail et: java.io.IOException: no route to host\n"
                + "WARNING queue.mail w\n"
                + "WARNING queue.mail wt: java.io.IOException: no route to"
                + " host\n"
                + "INFO queue.mail i\n"
                + "DEBUG queue.mail d\n", kept.toString());
        assert(kept.getEntries()[1].getThrown() == thrown);
    }

    /** 3.2 */
    public void testAnEntryLessGraveThanTheThresholdGoesNowhere() {
        Log log = log(Level.WARNING);

        log.error("e");
        log.warning("w");
        log.info("i");
        log.debug("d");

        assertEquals("ERROR queue.mail e\nWARNING queue.mail w\n",
                     kept.toString());
    }

    /** 3.2 */
    public void testALevelCanBeHadByItsName() {
        assert(Level.named("error") == Level.ERROR);
        assert(Level.named("Warning") == Level.WARNING);
        assert(Level.named("INFO") == Level.INFO);
        assert(Level.named("debug") == Level.DEBUG);
        try {
            Level.named("loud");
            fail("loud is a level");
        } catch (IllegalArgumentException e) {
            assertEquals("loud is not a level: error, warning, info or debug",
                         e.getMessage());
        }
    }

    /** 3.3 */
    public void testAnEntryBearsTheTimeItWasMade() {
        long before = System.currentTimeMillis();
        log(Level.DEBUG).info("now");
        long after = System.currentTimeMillis();

        long time = kept.getEntries()[0].getTime().getTime();
        assert(before <= time && time <= after);
    }

    /** 3.4 */
    public void testALogOfAnotherNameWritesToTheSamePlaces() {
        Log other = log(Level.WARNING).named("queue.typeset");

        other.warning("w");
        other.info("i");

        assertEquals("WARNING queue.typeset w\n", kept.toString());
    }

    /** 3.5 */
    public void testADestinationThatFailsStopsNothing() {
        Destination broken = new Destination() {
            public void write(LogEntry entry) throws IOException {
                throw new IOException("disk full");
            }
        };
        Destination worse = new Destination() {
            public void write(LogEntry entry) {
                throw new IllegalStateException("closed");
            }
        };
        Log log = new Log("queue.mail", Level.DEBUG,
                          new Destination[] {broken, worse, kept});
        java.io.PrintStream err = System.err;
        java.io.ByteArrayOutputStream said =
                new java.io.ByteArrayOutputStream();
        System.setErr(new java.io.PrintStream(said));
        try {
            log.error("still logged");
        } finally {
            System.setErr(err);
        }

        assertEquals("ERROR queue.mail still logged\n", kept.toString());
        assert(said.toString(), said.toString().indexOf("disk full") >= 0);
        assert(said.toString(), said.toString().indexOf("closed") >= 0);
    }
}
