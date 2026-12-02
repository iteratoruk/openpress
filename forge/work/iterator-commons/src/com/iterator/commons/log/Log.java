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

import java.util.Date;

/**
 * What a piece of a program is given to write its log to.  A log is
 * handed to what uses it; there is no table of logs to fetch one
 * from.
 *
 * <pre>
 *     Log log = new Log("mail-worker", Level.INFO, new Destination[] {
 *             new DailyFile(new File("/var/log/openpress"), "mail-worker"),
 *             new Syslog("loghost", 514, Syslog.LOCAL0, "mail-worker",
 *                        Level.WARNING)});
 *     new QueueWorker(claimer, consumer, 5000, log.named("queue.mail"));
 * </pre>
 *
 * <p>A log may be used by many threads at once.
 */
public class Log {

    private String name;
    private Level threshold;
    private Destination[] destinations;

    /**
     * @param name says what piece of the program writes here
     * @param threshold entries less grave than this go nowhere
     */
    public Log(String name, Level threshold, Destination[] destinations) {
        this.name = name;
        this.threshold = threshold;
        this.destinations = destinations;
    }

    /** A log that differs from this one in its name only. */
    public Log named(String name) {
        return new Log(name, threshold, destinations);
    }

    public void error(String message) {
        log(Level.ERROR, message, null);
    }

    public void error(String message, Throwable thrown) {
        log(Level.ERROR, message, thrown);
    }

    public void warning(String message) {
        log(Level.WARNING, message, null);
    }

    public void warning(String message, Throwable thrown) {
        log(Level.WARNING, message, thrown);
    }

    public void info(String message) {
        log(Level.INFO, message, null);
    }

    public void debug(String message) {
        log(Level.DEBUG, message, null);
    }

    private void log(Level level, String message, Throwable thrown) {
        if (!level.atLeast(threshold)) {
            return;
        }
        LogEntry entry = new LogEntry(new Date(), level, name, message,
                                      thrown);
        for (int i = 0; i < destinations.length; i++) {
            try {
                destinations[i].write(entry);
            } catch (Exception e) {
                // Whoever was only trying to log is not to be failed
                // by it; this is all that can be done.
                System.err.println("log " + name + ": could not write \""
                                   + message + "\": " + e);
            }
        }
    }
}
