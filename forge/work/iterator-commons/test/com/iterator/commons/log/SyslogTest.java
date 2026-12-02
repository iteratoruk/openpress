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
import java.io.InterruptedIOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.Date;

import junit.framework.TestCase;

/**
 * Sends to a socket of the test's own, not to a syslogd.  Section
 * numbers are those of the note doc/log.txt.
 */
public class SyslogTest extends TestCase {

    private DatagramSocket listener;
    private Syslog syslog;

    public SyslogTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            listener = new DatagramSocket();
            listener.setSoTimeout(1500);
            syslog = new Syslog("127.0.0.1", listener.getLocalPort(),
                                Syslog.LOCAL0, "mail-worker", Level.WARNING);
        } catch (IOException e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        listener.close();
    }

    private static LogEntry entry(Level level, String message,
                                  Throwable thrown) {
        return new LogEntry(new Date(), level, "queue.mail", message, thrown);
    }

    /** The next datagram; null if none comes. */
    private String received() throws IOException {
        DatagramPacket packet = new DatagramPacket(new byte[4096], 4096);
        try {
            listener.receive(packet);
        } catch (InterruptedIOException none) {
            return null;
        }
        return new String(packet.getData(), 0, packet.getLength(),
                          "ISO-8859-1");
    }

    /** 5.1, 5.2 */
    public void testAnErrorIsSentAsADatagram() throws IOException {
        syslog.write(entry(Level.ERROR, "no route to host", null));

        // 16 * 8 + 3
        assertEquals("<131>mail-worker: ERROR queue.mail no route to host",
                     received());
    }

    /** 5.2 */
    public void testAWarningHasItsOwnSeverity() throws IOException {
        syslog.write(entry(Level.WARNING, "slow", null));

        assertEquals("<132>mail-worker: WARNING queue.mail slow", received());
    }

    /** 5.1 */
    public void testEntriesLessGraveThanTheLevelSetAreNotSent()
            throws IOException {
        syslog.write(entry(Level.INFO, "sent", null));
        syslog.write(entry(Level.DEBUG, "idle", null));

        assert(received() == null);
    }

    /** 5.3 */
    public void testWhatWasThrownIsAddedAsText() throws IOException {
        syslog.write(entry(Level.ERROR, "could not send",
                           new IOException("no route to host")));

        assertEquals("<131>mail-worker: ERROR queue.mail could not send:"
                     + " java.io.IOException: no route to host", received());
    }

    /** 5.4 */
    public void testTheMessageIsOneLineOfAscii() throws IOException {
        syslog.write(entry(Level.ERROR, "line one\r\nline two\n\u00e9t\u00e9"
                                        + "\ttab \u2014 ~", null));

        assertEquals("<131>mail-worker: ERROR queue.mail line one  line two"
                     + " ?t? tab ? ~", received());
    }

    /** 5.4 */
    public void testADatagramHasAtMost1024Characters() throws IOException {
        StringBuffer message = new StringBuffer();
        for (int i = 0; i < 2000; i++) {
            message.append('x');
        }
        syslog.write(entry(Level.ERROR, message.toString(), null));

        String received = received();
        assertEquals(1024, received.length());
        assert(received.startsWith("<131>mail-worker: ERROR queue.mail xxx"));
    }
}
