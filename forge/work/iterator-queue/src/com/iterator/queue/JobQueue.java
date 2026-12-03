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

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

import com.iterator.sql.DatabaseSession;
import com.iterator.sql.SchemaChange;
import com.iterator.sql.StatementFile;

/**
 * The jobs of one kind, by name; where a job is put.
 */
public class JobQueue {

    /**
     * A row of PostgreSQL 6.5 holds about 8000 characters, envelope
     * and all.
     */
    private static final int LONGEST_BODY = 4000;

    private String name;

    public JobQueue(String name) {
        this.name = name;
    }

    /**
     * The library's own statements, for the application to list
     * with its own when it makes its mapper.
     */
    public static StatementFile statements() {
        return file("queue.sql");
    }

    /**
     * The changes that make the work table, for a migrator of the
     * series "queue".
     */
    public static SchemaChange[] changes() {
        return new SchemaChange[] {
            SchemaChange.beside(JobQueue.class, "001-jobs.sql"),
        };
    }

    private static StatementFile file(String name) {
        InputStream in = JobQueue.class.getResourceAsStream(name);
        if (in == null) {
            throw new IllegalStateException(name + " is not with the classes"
                                            + " of iterator-queue");
        }
        try {
            try {
                return new StatementFile(new InputStreamReader(in));
            } finally {
                in.close();
            }
        } catch (IOException e) {
            throw new IllegalStateException(name + ": " + e);
        }
    }

    /**
     * Puts a job on this queue, as part of the session's work: the
     * job is there if that work is committed, and not otherwise.
     *
     * @param job its correlation, content type and body
     * @exception IllegalArgumentException if the body is too long
     */
    public void put(DatabaseSession session, Job job) {
        String body = job.getBody();
        if (body != null && body.length() > LONGEST_BODY) {
            throw new IllegalArgumentException("the body of a job may have "
                    + LONGEST_BODY + " characters; this has "
                    + body.length());
        }
        job.setQueue(name);
        session.update("queue.put", job);
    }
}
