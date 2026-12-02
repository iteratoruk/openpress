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
 * One thing logged.
 */
public class LogEntry {

    private Date time;
    private Level level;
    private String name;
    private String message;
    private Throwable thrown;

    public LogEntry(Date time, Level level, String name, String message,
                    Throwable thrown) {
        this.time = time;
        this.level = level;
        this.name = name;
        this.message = message;
        this.thrown = thrown;
    }

    public Date getTime() {
        return time;
    }

    public Level getLevel() {
        return level;
    }

    /** The name of the log it was made by. */
    public String getName() {
        return name;
    }

    public String getMessage() {
        return message;
    }

    /** What was thrown; null if nothing was. */
    public Throwable getThrown() {
        return thrown;
    }
}
