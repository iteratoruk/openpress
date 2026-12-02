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

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps the entries it is given, for a test to read afterwards.
 */
public class MemoryDestination implements Destination {

    private List entries = new ArrayList();

    public synchronized void write(LogEntry entry) {
        entries.add(entry);
    }

    public synchronized LogEntry[] getEntries() {
        return (LogEntry[]) entries.toArray(new LogEntry[entries.size()]);
    }

    /**
     * The entries, a line each: level, name, message, and after a
     * colon what was thrown.
     */
    public synchronized String toString() {
        StringBuffer lines = new StringBuffer();
        for (int i = 0; i < entries.size(); i++) {
            LogEntry entry = (LogEntry) entries.get(i);
            lines.append(entry.getLevel()).append(' ')
                 .append(entry.getName()).append(' ')
                 .append(entry.getMessage());
            if (entry.getThrown() != null) {
                lines.append(": ").append(entry.getThrown());
            }
            lines.append('\n');
        }
        return lines.toString();
    }
}
