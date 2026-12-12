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
 * Claiming jobs and saying what became of them.  Section numbers
 * are those of the note doc/queue.txt.
 */
public class ClaimerTest extends TestCase {

    private static final String JOBS =
            "select body, state, attempts from job order by sequence";

    private WorkTable table;
    private Database database;

    public ClaimerTest(String name) {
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

    private void put(final String queue, final String body) {
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                Job job = new Job();
                job.setCorrelation("request-" + body);
                job.setContentType("text/plain");
                job.setBody(body);
                new JobQueue(queue).put(session, job);
                return null;
            }
        });
    }

    /** A claimer of the mail queue. */
    private Claimer claimer(int attemptsAllowed, int secondsBeforeRetry) {
        return new Claimer(database, "mail", attemptsAllowed,
                           secondsBeforeRetry);
    }

    /** 4.2 */
    public void testTheWaitingJobOfLeastSequenceIsClaimed()
            throws Exception {
        put("typeset", "t");
        put("mail", "a");
        put("mail", "b");

        Job job = claimer(3, 60).claim();

        assertEquals("a", job.getBody());
        assertEquals("mail", job.getQueue());
        assertEquals("request-a", job.getCorrelation());
        assertEquals("text/plain", job.getContentType());
        assertEquals(Job.CLAIMED, job.getState());
        assertEquals(0, job.getAttempts());
        assertEquals(new Integer(2), job.getSequence());
        assertEquals("t|waiting|0\na|claimed|0\nb|waiting|0",
                     table.found(JOBS));
    }

    /** 4.2 */
    public void testNothingIsClaimedFromAQueueWithNoWaitingJob()
            throws Exception {
        put("typeset", "t");

        assert(claimer(3, 60).claim() == null);
        assertEquals("t|waiting|0", table.found(JOBS));
    }

    /** 4.3, 4.4 */
    public void testAJobDoneIsKeptWithTheTimeAndTheNextIsClaimed()
            throws Exception {
        put("mail", "a");
        put("mail", "b");
        Claimer claimer = claimer(3, 60);

        claimer.done(claimer.claim());

        assertEquals("a|done|0\nb|waiting|0", table.found(JOBS));
        assertEquals("1", table.found("select count(*) from job where"
                + " body = 'a' and finished_at <= 'now'::datetime"));
        assertEquals("b", claimer.claim().getBody());
    }

    /** 4.5 */
    public void testAFailedAttemptIsCountedAndTheJobWaitsAgain()
            throws Exception {
        put("mail", "a");
        Claimer claimer = claimer(3, 60);

        claimer.failed(claimer.claim(), "no route to host");

        assertEquals("a|waiting|1|no route to host", table.found(
                "select body, state, attempts, trouble from job"));
        assertEquals("1", table.found("select count(*) from job where"
                + " not_before > 'now'::datetime + '50 seconds'::timespan"
                + " and not_before <= 'now'::datetime + '60 seconds'::timespan"
                + " and finished_at is null"));
    }

    /** 4.6 */
    public void testUntilAJobMayBeTriedAgainNothingBehindItIsClaimed()
            throws Exception {
        put("mail", "a");
        put("mail", "b");
        Claimer claimer = claimer(3, 60);
        claimer.failed(claimer.claim(), "no route to host");

        assert(claimer.claim() == null);
        assertEquals("a|waiting|1\nb|waiting|0", table.found(JOBS));
    }

    /** 4.5 */
    public void testWhenItsTimeHasComeAJobIsClaimedAgain() throws Exception {
        put("mail", "a");
        put("mail", "b");
        Claimer claimer = claimer(3, 1);
        claimer.failed(claimer.claim(), "no route to host");
        Thread.sleep(2500);

        Job again = claimer.claim();

        assertEquals("a", again.getBody());
        assertEquals(1, again.getAttempts());
        assertEquals("no route to host", again.getTrouble());
    }

    /** 4.7 */
    public void testAfterTheAttemptsAllowedAJobIsFailedAndTheNextTakenUp()
            throws Exception {
        put("mail", "a");
        put("mail", "b");
        Claimer claimer = claimer(2, 0);

        claimer.failed(claimer.claim(), "no route to host");
        claimer.failed(claimer.claim(), "connection refused");

        assertEquals("a|failed|2|connection refused\nb|waiting|0|null",
                     table.found("select body, state, attempts, trouble"
                                 + " from job order by sequence"));
        assertEquals("1", table.found("select count(*) from job where"
                + " body = 'a' and finished_at <= 'now'::datetime"));
        assertEquals("b", claimer.claim().getBody());
    }

    /** 4.8 */
    public void testAJobLeftClaimedIsClaimedAgainBeforeAnyOther()
            throws Exception {
        put("mail", "a");
        put("mail", "b");
        put("typeset", "t");
        claimer(3, 60).claim();
        new Claimer(database, "typeset", 3, 60).claim();

        Job again = claimer(3, 60).claim();

        assertEquals("a", again.getBody());
        assertEquals(Job.CLAIMED, again.getState());
        assertEquals("a|claimed|0\nb|waiting|0\nt|claimed|0",
                     table.found(JOBS));
    }

    /** 4.10 */
    public void testAFailedJobAPersonMakesWaitAgainIsClaimedAgain()
            throws Exception {
        put("mail", "a");
        put("mail", "b");
        Claimer claimer = claimer(1, 60);
        claimer.failed(claimer.claim(), "no such user");
        assertEquals("a|failed|1\nb|waiting|0", table.found(JOBS));

        // What whoever keeps the machine types.
        table.run("update job set state = 'waiting', attempts = 0,"
                  + " not_before = null where sequence = 1");

        Job again = claimer.claim();
        assertEquals("a", again.getBody());
        claimer.done(again);
        assertEquals("a|done|0\nb|waiting|0", table.found(JOBS));
    }

    /** 4.3 */
    public void testOnlyAClaimedJobCanBeSaidToBeDoneOrToHaveFailed()
            throws Exception {
        put("mail", "a");
        Claimer claimer = claimer(3, 60);
        Job job = claimer.claim();
        claimer.done(job);
        try {
            claimer.done(job);
            fail("done twice");
        } catch (IllegalStateException e) {
            assertEquals("job 1 is not claimed", e.getMessage());
        }
        try {
            claimer.failed(job, "too late");
            fail("failed after being done");
        } catch (IllegalStateException expected) {
        }
        assertEquals("a|done|0", table.found(JOBS));
    }
}
