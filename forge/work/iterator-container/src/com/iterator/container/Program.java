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
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.util.Map;

import com.iterator.commons.literal.ObjectLiteral;

/**
 * A wiring run as a program: its components are made and started,
 * and stopped again when the stop file appears.
 *
 * <pre>
 *     java com.iterator.container.Program /etc/openpress/mail-worker \
 *             /var/run/openpress/mail-worker.stop
 * </pre>
 *
 * <p>The stop file is how the program is told to stop, there being
 * nothing in Java 1.2 that runs when a process is killed.  The
 * program stops its components, removes the file to say that it
 * has, and ends.
 */
public class Program {

    private File wiring;
    private File stopFile;
    private long pause;

    /**
     * @param pause how often to look for the stop file, in
     *        milliseconds
     */
    public Program(File wiring, File stopFile, long pause) {
        this.wiring = wiring;
        this.stopFile = stopFile;
        this.pause = pause;
    }

    /**
     * Runs the wiring until the stop file appears.
     *
     * @exception WiringException if the wiring cannot be read, is
     *            mistaken, or its components will not start or stop
     */
    public void run() {
        Container container = started();
        stopWhenTold(container);
    }

    /** Makes the components and starts them. */
    private Container started() {
        Container container;
        try {
            container = new Container(ObjectLiteral.read(text()));
        } catch (IOException e) {
            throw new WiringException(wiring.getPath() + ": " + e);
        } catch (IllegalArgumentException e) {
            throw new WiringException(wiring.getPath() + ": "
                                      + e.getMessage());
        } catch (WiringException e) {
            throw new WiringException(wiring.getPath() + ": "
                                      + e.getMessage());
        }
        // One left from before would stop us before we had begun.
        stopFile.delete();
        container.start();
        return container;
    }

    /** Waits for the stop file, stops the components and removes it. */
    private void stopWhenTold(Container container) {
        try {
            while (!stopFile.exists()) {
                Thread.sleep(pause);
            }
        } catch (InterruptedException stopAllTheSame) {
        }
        try {
            container.stop();
        } finally {
            stopFile.delete();
        }
    }

    private String text() throws IOException {
        Reader in = new FileReader(wiring);
        try {
            StringBuffer text = new StringBuffer();
            char[] some = new char[4096];
            for (int n = in.read(some); n >= 0; n = in.read(some)) {
                text.append(some, 0, n);
            }
            return text.toString();
        } finally {
            in.close();
        }
    }

    /**
     * Runs a wiring.  The arguments are the file of the wiring and
     * the stop file.  The exit status is 0 when the program was
     * stopped by its stop file, 2 when it could not be started, 1
     * when it would not stop cleanly.
     */
    public static void main(String[] arguments) {
        if (arguments.length != 2) {
            System.err.println("usage: java " + Program.class.getName()
                               + " WIRING-FILE STOP-FILE");
            System.exit(2);
        }
        Program program = new Program(new File(arguments[0]),
                                      new File(arguments[1]), 1000);
        Container container = null;
        try {
            container = program.started();
        } catch (WiringException e) {
            System.err.println(e.getMessage());
            System.exit(2);
        }
        try {
            program.stopWhenTold(container);
        } catch (WiringException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
        System.exit(0);
    }
}
