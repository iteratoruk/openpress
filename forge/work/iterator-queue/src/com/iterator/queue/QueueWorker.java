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

import com.iterator.commons.log.Log;

/**
 * Does the jobs of one queue as they come, one at a time, on the
 * thread that runs it.  There is to be one worker to a queue.
 *
 * <pre>
 *     QueueWorker worker = new QueueWorker(
 *             new Claimer(database, "mail", 5, 300), mailer, 5000,
 *             log.named("queue.mail"));
 *     new Thread(worker).start();
 * </pre>
 */
public class QueueWorker implements Runnable {

    private Claimer claimer;
    private Consumer consumer;
    private long pause;
    private Log log;
    private boolean stopped = false;

    /** The thread start made; null if the worker was not so started. */
    private Thread own;

    /**
     * @param pause how long to wait, in milliseconds, before looking
     *        again when there was nothing to do
     * @param log where it says what became of each job; a job that
     *        fails an attempt is a warning, one given up an error
     */
    public QueueWorker(Claimer claimer, Consumer consumer, long pause,
                       Log log) {
        this.claimer = claimer;
        this.consumer = consumer;
        this.pause = pause;
        this.log = log;
    }

    /**
     * Does jobs on a thread of the worker's own, until told to
     * stop.
     */
    public synchronized void start() {
        own = new Thread(this, "worker");
        own.start();
    }

    /** Does jobs, on the thread that calls this, until told to stop. */
    public void run() {
        log.info("started");
        try {
            work();
        } finally {
            log.info("stopped");
        }
    }

    private void work() {
        while (!isStopped()) {
            Job job = null;
            try {
                job = claimer.claim();
            } catch (RuntimeException e) {
                log.error("could not look for a job", e);
            }
            if (job == null) {
                rest();
            } else {
                attempt(job);
            }
        }
    }

    /**
     * Tells the worker to stop.  It finishes the job it has in hand
     * and takes no more.  If the worker has a thread of its own
     * (start), this waits until that has finished, so that what the
     * worker needs can then be taken away safely.
     */
    public void stop() {
        Thread toWaitFor;
        synchronized (this) {
            stopped = true;
            notifyAll();
            toWaitFor = own;
        }
        if (toWaitFor != null && toWaitFor != Thread.currentThread()) {
            try {
                toWaitFor.join();
            } catch (InterruptedException noLongerWaiting) {
            }
        }
    }

    private synchronized boolean isStopped() {
        return stopped;
    }

    private void attempt(Job job) {
        Throwable thrown = null;
        try {
            consumer.consume(job);
        } catch (ThreadDeath e) {
            throw e;
        } catch (Throwable e) {
            thrown = e;
        }
        try {
            if (thrown == null) {
                claimer.done(job);
                log.info("job " + job.getSequence() + " done");
                return;
            }
            claimer.failed(job, thrown.toString());
            String failed = "job " + job.getSequence()
                    + " failed at attempt " + job.getAttempts();
            if (Job.FAILED.equals(job.getState())) {
                log.error(failed + " and is given up", thrown);
            } else {
                log.warning(failed + ", to be tried again", thrown);
            }
        } catch (RuntimeException e) {
            // The job is left claimed, and will be claimed again.
            log.error("could not record what became of job "
                      + job.getSequence(), e);
            rest();
        }
    }

    /** Waits out the pause, or until told to stop. */
    private synchronized void rest() {
        if (!stopped) {
            try {
                wait(pause);
            } catch (InterruptedException e) {
                stopped = true;
            }
        }
    }
}
