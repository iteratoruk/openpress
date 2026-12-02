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

/**
 * For the tests: a consumer a worker process can make by name, which
 * keeps the bodies of the jobs it is given where a test can see
 * them.
 */
public class RecordingConsumer implements Consumer {

    private static List bodies = new ArrayList();

    public void consume(Job job) {
        synchronized (bodies) {
            bodies.add(job.getBody());
            bodies.notifyAll();
        }
    }

    static void forget() {
        synchronized (bodies) {
            bodies.clear();
        }
    }

    /** Waits until so many jobs have been given, or a long time. */
    static String after(int jobs) throws InterruptedException {
        synchronized (bodies) {
            long limit = System.currentTimeMillis() + 20000;
            while (bodies.size() < jobs
                    && System.currentTimeMillis() < limit) {
                bodies.wait(500);
            }
            return bodies.toString();
        }
    }
}
