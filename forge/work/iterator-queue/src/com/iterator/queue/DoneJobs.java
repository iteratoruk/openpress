/*
 * iterator-queue: work to be done later, kept in a table.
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
package com.iterator.queue;

import java.util.HashMap;
import java.util.Map;

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.Work;

/**
 * Removes the jobs that were done long enough ago (note QUEUE-1,
 * section 8).  For cron:
 *
 * <pre>
 *     java com.iterator.container.Command WIRING-FILE doneJobs sweep
 * </pre>
 */
public class DoneJobs {

    private Database database;
    private String age;

    /**
     * @param daysKept how many days a done job is kept after it was
     *        finished
     */
    public DoneJobs(Database database, int daysKept) {
        this.database = database;
        this.age = daysKept + " days";
    }

    /** Removes the done jobs of every queue that are older than that. */
    public void sweep() {
        final Map asked = new HashMap();
        asked.put("age", age);
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                session.update("queue.sweep", asked);
                return null;
            }
        });
    }
}
