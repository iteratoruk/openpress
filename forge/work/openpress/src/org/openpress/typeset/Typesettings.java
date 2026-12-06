/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 The Open Press Project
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
package org.openpress.typeset;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.iterator.queue.Job;
import com.iterator.queue.JobQueue;
import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.StatementFile;

import org.openpress.Tables;
import org.openpress.work.Revision;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The record of typesettings, never changed, and the queue "typeset"
 * of what is to be typeset (note TYPESET-1).
 */
public class Typesettings {

    private static final JobQueue TYPESET = new JobQueue("typeset");

    private Database database;
    private Works works;

    public Typesettings(Database database, Works works) {
        this.database = database;
        this.works = works;
    }

    public static StatementFile statements() {
        return Tables.file(Typesettings.class, "typesettings.sql");
    }

    /**
     * Puts on the queue, in the caller's transaction, a job to
     * typeset a revision (3.1).
     */
    public static void queue(DatabaseSession session, String handle,
                             int revisionNo) {
        Map body = new HashMap();
        body.put("work", handle);
        body.put("revision", new Integer(revisionNo));
        Job job = new Job();
        job.writeBody(body);
        TYPESET.put(session, job);
    }

    /**
     * Puts on the queue a job to typeset a revision again: for the
     * shell, through Command (3.2).
     *
     * @exception IllegalArgumentException if there is no such
     *            revision
     */
    public void queue(final String handle, String revision) {
        final int revisionNo;
        try {
            revisionNo = Integer.parseInt(revision);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("\"" + revision
                    + "\" is not the number of a revision");
        }
        if (revisionOf(works.find(handle), revisionNo) == null) {
            throw new IllegalArgumentException("there is no revision "
                    + revisionNo + " of " + handle);
        }
        database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                queue(session, handle, revisionNo);
                return null;
            }
        });
    }

    /** The revision of that number, or null if the work has none. */
    static Revision revisionOf(Work work, int revisionNo) {
        if (work == null) {
            return null;
        }
        List revisions = work.getRevisions();
        for (int i = 0; i < revisions.size(); i++) {
            Revision revision = (Revision) revisions.get(i);
            if (revision.getRevisionNo() == revisionNo) {
                return revision;
            }
        }
        return null;
    }

    /** A number for a typesetting about to be done. */
    public int next() {
        Typesetting next = (Typesetting) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return session.queryOne("typesetting.next", null,
                                        Typesetting.class);
            }
        });
        return next.getTypesettingNo();
    }

    /** Records a typesetting, numbered by next() (6.2). */
    public void record(final Typesetting typesetting) {
        database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                session.update("typesetting.insert", typesetting);
                return null;
            }
        });
    }

    /** The typesetting of that number, or null. */
    public Typesetting numbered(int typesettingNo) {
        final Typesetting asked = new Typesetting();
        asked.setTypesettingNo(typesettingNo);
        return (Typesetting) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return session.queryOne("typesetting.numbered", asked,
                                        Typesetting.class);
            }
        });
    }

    /** The latest typesetting of a revision, or null if none (6.3). */
    public Typesetting latest(int workNo, int revisionNo) {
        final Typesetting asked = new Typesetting();
        asked.setWorkNo(workNo);
        asked.setRevisionNo(revisionNo);
        return (Typesetting) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return session.queryOne("typesetting.latest", asked,
                                        Typesetting.class);
            }
        });
    }

    /** The same, within a transaction of the caller's. */
    public static Typesetting latest(DatabaseSession session, int workNo,
                                     int revisionNo) {
        Typesetting asked = new Typesetting();
        asked.setWorkNo(workNo);
        asked.setRevisionNo(revisionNo);
        return (Typesetting) session.queryOne("typesetting.latest", asked,
                                              Typesetting.class);
    }
}
