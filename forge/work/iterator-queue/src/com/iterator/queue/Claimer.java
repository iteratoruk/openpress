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

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.Work;

/**
 * Takes the jobs of one queue, one at a time and in order, to be
 * done, and records what became of each.
 *
 * <p>There is to be one claimer to a queue, and it is to have one
 * job claimed at a time: claim, then done or failed, then claim
 * again.  That is what keeps the jobs of a queue in order.  A job
 * that has failed and is waiting to be tried again holds up the
 * jobs behind it.
 */
public class Claimer {

    /** No more of what went wrong is kept than this. */
    private static final int LONGEST_TROUBLE = 1000;

    private Database database;
    private String queue;
    private int attemptsAllowed;
    private int secondsBeforeRetry;

    /**
     * @param attemptsAllowed how many times a job is tried before it
     *        is given up as failed
     * @param secondsBeforeRetry how long a job waits after a failed
     *        attempt
     */
    public Claimer(Database database, String queue, int attemptsAllowed,
                   int secondsBeforeRetry) {
        this.database = database;
        this.queue = queue;
        this.attemptsAllowed = attemptsAllowed;
        this.secondsBeforeRetry = secondsBeforeRetry;
    }

    /**
     * Claims the next job of the queue.  A job found claimed
     * already was being done when a claimer stopped, or what became
     * of it could not be recorded; it is claimed again, before any
     * other, and so may be done twice.
     *
     * @return the job; null if there is none to do, or the first
     *         of them may not be tried again yet
     */
    public Job claim() {
        final Job ofTheQueue = new Job();
        ofTheQueue.setQueue(queue);
        return (Job) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                Job next = (Job) session.queryOne("queue.next", ofTheQueue,
                                                  Job.class);
                if (next == null || !next.isDue()) {
                    return null;
                }
                changed(session.update("queue.claim", next), next,
                        "to be claimed");
                next.setState(Job.CLAIMED);
                return next;
            }
        });
    }

    /**
     * Records that a claimed job has been done.
     *
     * @exception IllegalStateException if the job is not claimed
     */
    public void done(final Job job) {
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                changed(session.update("queue.done", job), job, Job.CLAIMED);
                return null;
            }
        });
        job.setState(Job.DONE);
    }

    /**
     * Records that the attempt at a claimed job failed.  The job
     * waits to be tried again, unless that was the last attempt
     * allowed, when it is given up as failed.
     *
     * @param trouble what went wrong, for a person to read
     * @exception IllegalStateException if the job is not claimed
     */
    public void failed(final Job job, String trouble) {
        if (trouble != null && trouble.length() > LONGEST_TROUBLE) {
            trouble = trouble.substring(0, LONGEST_TROUBLE);
        }
        final FailedAttempt attempt = new FailedAttempt(job.getSequence(),
                trouble, secondsBeforeRetry);
        final boolean last = job.getAttempts() + 1 >= attemptsAllowed;
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                changed(session.update(last ? "queue.fail" : "queue.retry",
                                       attempt), job, Job.CLAIMED);
                return null;
            }
        });
        job.setAttempts(job.getAttempts() + 1);
        job.setTrouble(trouble);
        job.setState(last ? Job.FAILED : Job.WAITING);
    }

    /** Sees that a statement changed the job it was meant to. */
    private static void changed(int rows, Job job, String expected) {
        if (rows != 1) {
            throw new IllegalStateException("job " + job.getSequence()
                    + " is not " + expected);
        }
    }
}
