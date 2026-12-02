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
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

/**
 * The syslog of a host, reached by datagram: the alarm, where a
 * file is the record.  Only entries grave enough are sent, a line
 * each, without stack traces.  A datagram that is lost is lost in
 * silence.
 */
public class Syslog implements Destination {

    /** The usual port. */
    public static final int PORT = 514;

    /** The first of the eight facilities left for local use. */
    public static final int LOCAL0 = 16;

    /** A syslog message is no longer than this. */
    private static final int LONGEST = 1024;

    private InetAddress host;
    private int port;
    private int facility;
    private String tag;
    private Level atLeast;
    private DatagramSocket socket;

    /**
     * @param facility LOCAL0, or LOCAL0 + 1 and so on to LOCAL0 + 7
     * @param tag names the program in each line
     * @param atLeast entries less grave than this are not sent
     * @exception IOException if the host is not known or there is
     *            no socket to be had
     */
    public Syslog(String host, int port, int facility, String tag,
                  Level atLeast) throws IOException {
        this.host = InetAddress.getByName(host);
        this.port = port;
        this.facility = facility;
        this.tag = tag;
        this.atLeast = atLeast;
        this.socket = new DatagramSocket();
    }

    public void write(LogEntry entry) throws IOException {
        if (!entry.getLevel().atLeast(atLeast)) {
            return;
        }
        StringBuffer line = new StringBuffer();
        line.append('<')
            .append(facility * 8 + entry.getLevel().getSeverity())
            .append('>').append(tag).append(": ");
        plain(entry.getLevel() + " " + entry.getName() + " "
              + entry.getMessage(), line);
        if (entry.getThrown() != null) {
            plain(": " + entry.getThrown(), line);
        }
        if (line.length() > LONGEST) {
            line.setLength(LONGEST);
        }
        // Every character is ASCII by now, a byte each.
        byte[] bytes = line.toString().getBytes("ISO-8859-1");
        socket.send(new DatagramPacket(bytes, bytes.length, host, port));
    }

    /** Adds text as syslog can carry it: one line of ASCII. */
    private static void plain(String text, StringBuffer line) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\r' || c == '\t') {
                line.append(' ');
            } else if (c < ' ' || c > '~') {
                line.append('?');
            } else {
                line.append(c);
            }
        }
    }
}
