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

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.TimeZone;

/**
 * A file for each day, in one directory: mail-worker.2000-01-31.log.
 * Everything is added at the end and nothing is ever overwritten,
 * so there is nothing to rotate; old files are for cron to remove.
 *
 * <p>An entry is a line, with the stack trace of what was thrown on
 * the lines after it:
 *
 * <pre>
 * 2000-01-31 12:34:56.789 ERROR   queue.mail no route to host
 * </pre>
 */
public class DailyFile implements Destination {

    /** The longest name of a level. */
    private static final int LEVEL_WIDTH = 7;

    private File directory;
    private String program;
    private SimpleDateFormat day;
    private SimpleDateFormat moment;

    /** The day of the file that is open; null if none is. */
    private String today;
    private PrintWriter file;

    /** A daily file kept by the machine's own clock. */
    public DailyFile(File directory, String program) {
        this(directory, program, TimeZone.getDefault());
    }

    /**
     * @param zone the time zone whose midnight ends a day
     */
    public DailyFile(File directory, String program, TimeZone zone) {
        this.directory = directory;
        this.program = program;
        day = new SimpleDateFormat("yyyy-MM-dd");
        day.setTimeZone(zone);
        moment = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
        moment.setTimeZone(zone);
    }

    public synchronized void write(LogEntry entry) throws IOException {
        String itsDay = day.format(entry.getTime());
        if (!itsDay.equals(today)) {
            close();
            File path = new File(directory, program + "." + itsDay + ".log");
            // true: add to what is there.
            file = new PrintWriter(new OutputStreamWriter(
                    new FileOutputStream(path.getPath(), true)));
            today = itsDay;
        }
        StringBuffer line = new StringBuffer(moment.format(entry.getTime()));
        line.append(' ').append(entry.getLevel());
        for (int i = entry.getLevel().toString().length(); i <= LEVEL_WIDTH;
                i++) {
            line.append(' ');
        }
        line.append(entry.getName()).append(' ').append(entry.getMessage());
        file.println(line);
        if (entry.getThrown() != null) {
            entry.getThrown().printStackTrace(file);
        }
        file.flush();
        // A PrintWriter keeps its failures to itself until asked.
        if (file.checkError()) {
            close();
            throw new IOException("could not write to the log of " + itsDay
                                  + " in " + directory);
        }
    }

    /** Lets go of the file that is open.  Writing opens it again. */
    public synchronized void close() {
        if (file != null) {
            file.close();
            file = null;
            today = null;
        }
    }
}
