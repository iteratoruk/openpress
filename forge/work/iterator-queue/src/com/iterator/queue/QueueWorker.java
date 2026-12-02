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

/**
 * Does the jobs of one queue as they come, one at a time, on the
 * thread that runs it.  There is to be one worker to a queue.
 *
 * <pre>
 *     QueueWorker worker = new QueueWorker(
 *             new Claimer(database, "mail", 5, 300), mailer, 5000);
 *     new Thread(worker).start();
 * </pre>
 */
public class QueueWorker implements Runnable {

    private Claimer claimer;
    private Consumer consumer;
    private long pause;
    private boolean stopped = false;

    /**
     * @param pause how long to wait, in milliseconds, before looking
     *        again when there was nothing to do
     */
    public QueueWorker(Claimer claimer, Consumer consumer, long pause) {
        this.claimer = claimer;
        this.consumer = consumer;
        this.pause = pause;
    }

    /** Does jobs until told to stop. */
    public void run() {
        while (!isStopped()) {
            Job job = null;
            try {
                job = claimer.claim();
            } catch (RuntimeException e) {
                complain("could not look for a job", e);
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
     * and takes no more.
     */
    public synchronized void stop() {
        stopped = true;
        notifyAll();
    }

    private synchronized boolean isStopped() {
        return stopped;
    }

    private void attempt(Job job) {
        String trouble = null;
        try {
            consumer.consume(job);
        } catch (ThreadDeath e) {
            throw e;
        } catch (Throwable e) {
            trouble = e.toString();
        }
        try {
            if (trouble == null) {
                claimer.done(job);
            } else {
                claimer.failed(job, trouble);
            }
        } catch (RuntimeException e) {
            // The job is left claimed, and will be claimed again.
            complain("could not record what became of job "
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

    // Until iterator-commons has a log to write to.
    private void complain(String what, RuntimeException e) {
        System.err.println("iterator-queue: " + what + ": " + e);
    }
}
