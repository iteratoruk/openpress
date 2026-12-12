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

import junit.framework.TestCase;

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.Work;

/** Removing what is done (note QUEUE-1, section 8). */
public class DoneJobsTest extends TestCase {

    private WorkTable table;
    private Database database;

    public DoneJobsTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            table = new WorkTable();
            database = table.database();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            table.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    /** A job of that state, finished so many days ago if at all. */
    private void job(final String queue, final String body, String state,
                     int daysAgo) throws Exception {
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                Job job = new Job();
                job.setContentType("text/plain");
                job.setBody(body);
                new JobQueue(queue).put(session, job);
                return null;
            }
        });
        table.run("update job set state = '" + state + "'"
                  + (daysAgo < 0 ? "" : ", finished_at = 'now'::datetime - '"
                                        + daysAgo + " days'::timespan")
                  + " where body = '" + body + "'");
    }

    private String left() throws Exception {
        return table.found("select body from job order by sequence");
    }

    /** 8.2 */
    public void testJobsDoneLongAgoAreRemovedFromEveryQueue()
            throws Exception {
        job("mail", "a letter of forty days ago", "done", 40);
        job("typeset", "a paper of thirty-one days ago", "done", 31);
        job("mail", "a letter of twenty-nine days ago", "done", 29);
        job("mail", "a letter of today", "done", 0);
        new DoneJobs(database, 30).sweep();
        assertEquals("a letter of twenty-nine days ago\na letter of today",
                     left());
        // Kept a shorter time, more goes.
        new DoneJobs(database, 7).sweep();
        assertEquals("a letter of today", left());
    }

    /** 8.3 */
    public void testWhatIsNotDoneIsNeverRemoved() throws Exception {
        job("mail", "failed long ago", "failed", 400);
        job("mail", "waiting", "waiting", -1);
        job("mail", "claimed", "claimed", -1);
        job("mail", "done long ago", "done", 400);
        new DoneJobs(database, 30).sweep();
        assertEquals("failed long ago\nwaiting\nclaimed", left());
    }
}
