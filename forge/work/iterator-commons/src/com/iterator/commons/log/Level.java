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

/**
 * How grave an entry in a log is.
 */
public final class Level {

    public static final Level ERROR = new Level("ERROR", 3, 0);
    public static final Level WARNING = new Level("WARNING", 4, 1);
    public static final Level INFO = new Level("INFO", 6, 2);
    public static final Level DEBUG = new Level("DEBUG", 7, 3);

    private String name;
    private int severity;
    private int rank;

    private Level(String name, int severity, int rank) {
        this.name = name;
        this.severity = severity;
        this.rank = rank;
    }

    /**
     * The level of that name, as a file of settings would have it:
     * error, warning, info or debug, in capitals or not.
     *
     * @exception IllegalArgumentException if there is none
     */
    public static Level named(String name) {
        Level[] all = {ERROR, WARNING, INFO, DEBUG};
        for (int i = 0; i < all.length; i++) {
            if (all[i].name.equalsIgnoreCase(name)) {
                return all[i];
            }
        }
        throw new IllegalArgumentException(name + " is not a level: error,"
                                           + " warning, info or debug");
    }

    /** Whether this is as grave as the other, or graver. */
    public boolean atLeast(Level other) {
        return rank <= other.rank;
    }

    /** What syslog calls this level: 3 for an error, 7 for debug. */
    public int getSeverity() {
        return severity;
    }

    public String toString() {
        return name;
    }
}
