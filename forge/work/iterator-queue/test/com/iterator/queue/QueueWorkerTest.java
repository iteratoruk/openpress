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

import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import com.iterator.commons.log.Destination;
import com.iterator.commons.log.Level;
import com.iterator.commons.log.Log;
import com.iterator.commons.log.MemoryDestination;
import com.iterator.sql.Database;
import com.iterator.sql.DatabaseException;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.Work;

/**
 * Doing the jobs of a queue as they come.  Section numbers are those
 * of the note doc/queue.txt.
 */
public class QueueWorkerTest extends TestCase {

    private static final String JOBS =
            "select body, state, attempts, trouble from job order by sequence";

    private WorkTable table;
    private Database database;
    private QueueWorker worker;
    private MemoryDestination logged = new MemoryDestination();
    private Thread thread;

    public QueueWorkerTest(String name) {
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
            if (worker != null) {
                worker.stop();
                if (thread != null) {
                    thread.join(20000);
                }
            }
            table.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private void put(final String body) {
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                Job job = new Job();
                job.setBody(body);
                new JobQueue("mail").put(session, job);
                return null;
            }
        });
    }

    /** Keeps the bodies of the jobs it is given; fails those named. */
    private static class Recorder implements Consumer {
        private List bodies = new ArrayList();

        public synchronized void consume(Job job) throws Exception {
            bodies.add(job.getBody());
            notifyAll();
            if (job.getBody().startsWith("bad")) {
                throw new java.io.IOException("no route to host");
            }
        }

        /** Waits until so many jobs have been given, or a long time. */
        synchronized String after(int jobs) throws InterruptedException {
            long limit = System.currentTimeMillis() + 20000;
            while (bodies.size() < jobs
                    && System.currentTimeMillis() < limit) {
                wait(500);
            }
            return bodies.toString();
        }
    }

    private void start(Claimer claimer, Consumer consumer, long pause) {
        worker = new QueueWorker(claimer, consumer, pause,
                new Log("queue.mail", Level.DEBUG,
                        new Destination[] {logged}));
        thread = new Thread(worker);
        thread.start();
    }

    private void stopAndWait() throws InterruptedException {
        worker.stop();
        thread.join(20000);
        assert("the worker did not stop", !thread.isAlive());
    }

    /** 5.1, 5.2 */
    public void testJobsAreDoneInOrderAndRecordedDone() throws Exception {
        put("a");
        put("b");
        Recorder recorder = new Recorder();
        start(new Claimer(database, "mail", 3, 60), recorder, 200);

        assertEquals("[a, b]", recorder.after(2));
        stopAndWait();
        assertEquals("a|done|0|null\nb|done|0|null", table.found(JOBS));
        assertEquals("INFO queue.mail started\n"
                     + "INFO queue.mail job 1 done\n"
                     + "INFO queue.mail job 2 done\n"
                     + "INFO queue.mail stopped\n", logged.toString());
    }

    /** 5.3 */
    public void testAJobPutWhileTheWorkerIsIdleIsFoundAtItsNextLook()
            throws Exception {
        Recorder recorder = new Recorder();
        start(new Claimer(database, "mail", 3, 60), recorder, 200);
        Thread.sleep(1000);
        put("late");

        assertEquals("[late]", recorder.after(1));
    }

    /** 5.2 */
    public void testAConsumerThatThrowsHasFailedTheAttempt()
            throws Exception {
        put("bad");
        put("b");
        Recorder recorder = new Recorder();
        start(new Claimer(database, "mail", 2, 0), recorder, 200);

        assertEquals("[bad, bad, b]", recorder.after(3));
        stopAndWait();
        assertEquals("bad|failed|2|java.io.IOException: no route to host\n"
                     + "b|done|0|null", table.found(JOBS));
        assertEquals("INFO queue.mail started\n"
                     + "WARNING queue.mail job 1 failed at attempt 1, to be"
                     + " tried again: java.io.IOException: no route to host\n"
                     + "ERROR queue.mail job 1 failed at attempt 2 and is"
                     + " given up: java.io.IOException: no route to host\n"
                     + "INFO queue.mail job 2 done\n"
                     + "INFO queue.mail stopped\n", logged.toString());
    }

    /** 5.4 */
    public void testTheWorkerOutlivesTroubleWithTheDatabase()
            throws Exception {
        put("a");
        final int[] claims = new int[1];
        Claimer shaky = new Claimer(database, "mail", 3, 60) {
            public Job claim() {
                if (claims[0]++ < 2) {
                    throw new DatabaseException("the database is away", null);
                }
                return super.claim();
            }
        };
        Recorder recorder = new Recorder();
        start(shaky, recorder, 200);

        assertEquals("[a]", recorder.after(1));
        stopAndWait();
        assertEquals("INFO queue.mail started\n"
                     + "ERROR queue.mail could not look for a job:"
                     + " com.iterator.sql.DatabaseException: the database is"
                     + " away\n"
                     + "ERROR queue.mail could not look for a job:"
                     + " com.iterator.sql.DatabaseException: the database is"
                     + " away\n"
                     + "INFO queue.mail job 1 done\n"
                     + "INFO queue.mail stopped\n", logged.toString());
    }

    /** 5.6 */
    public void testAWorkerStartedOnAThreadOfItsOwnIsWaitedForWhenStopped()
            throws Exception {
        put("a");
        final boolean[] begun = new boolean[1];
        Consumer slow = new Consumer() {
            public void consume(Job job) throws Exception {
                synchronized (begun) {
                    begun[0] = true;
                    begun.notifyAll();
                }
                Thread.sleep(2000);
            }
        };
        worker = new QueueWorker(new Claimer(database, "mail", 3, 60), slow,
                200, new Log("queue.mail", Level.DEBUG,
                             new Destination[] {logged}));
        worker.start();
        synchronized (begun) {
            long limit = System.currentTimeMillis() + 20000;
            while (!begun[0] && System.currentTimeMillis() < limit) {
                begun.wait(500);
            }
        }

        worker.stop();

        // No waiting here: stop has done it.
        assertEquals("a|done|0|null", table.found(JOBS));
        assertEquals("INFO queue.mail started\n"
                     + "INFO queue.mail job 1 done\n"
                     + "INFO queue.mail stopped\n", logged.toString());
    }

    /** 5.5 */
    public void testAStoppedWorkerFinishesTheJobInHandAndTakesNoMore()
            throws Exception {
        put("a");
        put("b");
        final Object[] gate = new Object[] {new Object()};
        final boolean[] begun = new boolean[1];
        Consumer slow = new Consumer() {
            public void consume(Job job) throws Exception {
                synchronized (gate[0]) {
                    begun[0] = true;
                    gate[0].notifyAll();
                    gate[0].wait(3000);
                }
            }
        };
        start(new Claimer(database, "mail", 3, 60), slow, 200);
        synchronized (gate[0]) {
            long limit = System.currentTimeMillis() + 20000;
            while (!begun[0] && System.currentTimeMillis() < limit) {
                gate[0].wait(500);
            }
        }

        stopAndWait();

        assertEquals("a|done|0|null\nb|waiting|0|null", table.found(JOBS));
    }
}
