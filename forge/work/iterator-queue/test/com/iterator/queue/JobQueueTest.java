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

/**
 * Putting jobs.  Section numbers are those of the note
 * doc/queue.txt.
 */
public class JobQueueTest extends TestCase {

    private WorkTable table;
    private Database database;
    private JobQueue mail = new JobQueue("mail");

    public JobQueueTest(String name) {
        super(name);
    }

    // JUnit 2 declares setUp and tearDown without a throws clause.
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

    private static Job job(String body) {
        Job job = new Job();
        job.setCorrelation("request-17");
        job.setContentType("text/x-object");
        job.setBody(body);
        return job;
    }

    private void put(final JobQueue queue, final Job job) {
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                queue.put(session, job);
                return null;
            }
        });
    }

    /** 3.1, 3.2, 3.3 */
    public void testAJobPutIsRecordedWaitingAndNotYetAttempted()
            throws Exception {
        put(mail, job("{ to: 17 }"));

        assertEquals("mail|request-17|text/x-object|{ to: 17 }|waiting|0",
                     table.found("select queue, correlation, content_type,"
                                 + " body, state, attempts from job"));
    }

    /** 3.1 */
    public void testAJobIsNotRecordedIfTheWorkAroundItIsRolledBack()
            throws Exception {
        try {
            database.transact(new Work() {
                public Object run(DatabaseSession session) {
                    mail.put(session, job("{ to: 17 }"));
                    throw new IllegalArgumentException("no");
                }
            });
        } catch (IllegalArgumentException expected) {
        }

        assertEquals("0", table.found("select count(*) from job"));
    }

    /** 3.3 */
    public void testEachJobPutHasAGreaterSequenceThanThoseBefore()
            throws Exception {
        put(mail, job("first"));
        put(new JobQueue("typeset"), job("second"));
        put(mail, job("third"));

        assertEquals("first\nsecond\nthird",
                     table.found("select body from job order by sequence"));
    }

    /** 3.4 */
    public void testABodyOfMoreThan4000CharactersIsRefused()
            throws Exception {
        StringBuffer body = new StringBuffer();
        for (int i = 0; i < 4000; i++) {
            body.append('x');
        }
        put(mail, job(body.toString()));
        final Job tooLong = job(body.append('x').toString());
        try {
            database.transact(new Work() {
                public Object run(DatabaseSession session) {
                    mail.put(session, tooLong);
                    return null;
                }
            });
            fail("a body of 4001 characters was taken");
        } catch (IllegalArgumentException e) {
            assertEquals("the body of a job may have 4000 characters; this"
                         + " has 4001", e.getMessage());
        }
        assertEquals("1", table.found("select count(*) from job"));
    }

    /** 3.5 */
    public void testTheTableIsChangeOneOfTheSeriesQueue() throws Exception {
        assertEquals("queue|1|jobs", table.found(
                "select series, number, name from schema_change"));
    }
}
