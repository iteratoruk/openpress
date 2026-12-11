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
package org.openpress.work;

import java.util.ArrayList;
import java.util.List;

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.StatementFile;

import org.openpress.Tables;
import org.openpress.files.FileStore;
import org.openpress.files.StoredFile;

/**
 * The works Open Press holds: a manuscript is submitted and becomes
 * a work, a work is revised, and a work is found by its handle with
 * all its revisions and its history.  What is stored of a revision
 * is never changed.  The note doc/works.txt has the whole of it.
 *
 * <pre>
 *     Works works = new Works(database, fileStore, "1999.1");
 *     Work work = works.submit(manuscript);      // 1999.1/0042
 *     work = works.revise(work.getHandle(), better);
 * </pre>
 *
 * <p>The database given must have a mapper that knows statements().
 * (The piece of work a transaction does is com.iterator.sql.Work,
 * written out in full here because a Work is something else.)
 */
public class Works {

    private static final int LONGEST_TITLE = 500;
    private static final int LONGEST_ABSTRACT = 4000;

    private Database database;
    private FileStore store;
    private String prefix;

    /**
     * @param prefix the naming authority's part of every handle
     */
    /** The store its files are kept in. */
    public FileStore getStore() {
        return store;
    }

    public Works(Database database, FileStore store, String prefix) {
        this.database = database;
        this.store = store;
        this.prefix = prefix;
    }

    /** The statements this needs, for the mapper of its database. */
    public static StatementFile statements() {
        return Tables.file(Works.class, "works.sql");
    }

    /**
     * Stores a manuscript as revision 1 of a new work.
     *
     * @return the work, as find would give it
     * @exception IllegalArgumentException if the manuscript is not
     *            fit to be stored; the message says why
     */
    public Work submit(final Manuscript manuscript) {
        check(manuscript);
        return (Work) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return submit(session, manuscript, null);
            }
        });
    }

    /**
     * Stores a manuscript as revision 1 of a new work, in the
     * caller's transaction (SUBMIT-1, 4.6).
     *
     * @param personNo who submitted it; null for nobody known
     * @return the work, as find would give it
     * @exception IllegalArgumentException if the manuscript is not
     *            fit to be stored; the message says why
     */
    public Work submit(DatabaseSession session, Manuscript manuscript,
                       Integer personNo) {
        check(manuscript);
        Work work = (Work) session.queryOne("work.nextNumber", null,
                                            Work.class);
        work.setHandle(prefix + "/" + digits(work.getWorkNo()));
        work.setState(Work.SUBMITTED);
        session.update("work.insert", work);
        store(session, work, manuscript);
        happened(session, work, WorkEvent.SUBMITTED, Work.SUBMITTED,
                 personNo);
        return read(session, work.getHandle());
    }

    /**
     * Stores a manuscript as the next revision of a work.
     *
     * @exception IllegalArgumentException if there is no such work,
     *            or the manuscript is not fit to be stored
     */
    public Work revise(final String handle, final Manuscript manuscript) {
        check(manuscript);
        return (Work) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                // Whoever else is revising this work waits here.
                Work work = lock(session, handle);
                if (work == null) {
                    throw new IllegalArgumentException("there is no work "
                                                       + handle);
                }
                return revise(session, work, manuscript, work.getState(),
                              null);
            }
        });
    }

    /**
     * Stores a manuscript as the next revision of a work, within a
     * transaction of the caller's, who holds the work (lock).
     *
     * @param state the state the work is then in
     * @param personNo who sent it; null if that is not known
     * @return the work as it then is
     * @exception IllegalArgumentException if the manuscript is not
     *            fit to be stored
     */
    public Work revise(DatabaseSession session, Work held,
                       Manuscript manuscript, String state,
                       Integer personNo) {
        check(manuscript);
        store(session, held, manuscript);
        happened(session, held, WorkEvent.REVISED, state, personNo);
        return read(session, held.getHandle());
    }

    /**
     * The work of that handle, with its revisions and its history;
     * null if there is none.
     */
    public Work find(final String handle) {
        return (Work) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return read(session, handle);
            }
        });
    }

    /**
     * The check that state and history agree: the handles of the
     * works whose state is not the one their history ends in, or
     * that have no history.  It should be empty.
     */
    public List disagreements() {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                List works = session.query("work.disagreements", null,
                                           Work.class);
                List handles = new ArrayList();
                for (int i = 0; i < works.size(); i++) {
                    handles.add(((Work) works.get(i)).getHandle());
                }
                return handles;
            }
        });
    }

    // What follows is done within a transaction.

    /**
     * The work of that handle, held: whoever else asks for it so
     * waits until this transaction is over.
     *
     * @return its number, handle and state; null if there is none
     */
    public static Work lock(DatabaseSession session, String handle) {
        Work asked = new Work();
        asked.setHandle(handle);
        return (Work) session.queryOne("work.lock", asked, Work.class);
    }

    /**
     * Records that something happened to a work in the course of the
     * editorial work, and the state it is then in (WORK-1, 7.4).
     *
     * @param personNo who made it happen
     */
    public static void record(DatabaseSession session, Work work,
                              String event, String state, int personNo) {
        happened(session, work, event, state, new Integer(personNo));
    }

    /**
     * Records something that was done to a work by the press itself
     * and by none of its people (WITHHOLD-1, 3.3).
     */
    public static void record(DatabaseSession session, Work work,
                              String event, String state) {
        happened(session, work, event, state, null);
    }

    /**
     * Adds to a work's history and sets its state, together: the
     * only place either is written.
     */
    private static void happened(DatabaseSession session, Work work,
                                 String event, String state,
                                 Integer personNo) {
        WorkEvent happened = new WorkEvent();
        happened.setWorkNo(work.getWorkNo());
        happened.setPersonNo(personNo);
        happened.setEvent(event);
        happened.setState(state);
        session.update("event.insert", happened);
        work.setState(state);
        session.update("work.setState", work);
    }

    /** Stores a manuscript as the next revision of a work. */
    private void store(DatabaseSession session, Work work,
                       Manuscript manuscript) {
        Revision revision = (Revision) session.queryOne("revision.next",
                work, Revision.class);
        revision.setWorkNo(work.getWorkNo());
        revision.setTitle(manuscript.getTitle().trim());
        revision.setAbstract(manuscript.getAbstract());
        String directory = "works/" + digits(work.getWorkNo()) + "/"
                + revision.getRevisionNo();
        // Files may be there from a revision of this number that
        // failed to be stored.  No revision owns them.
        store.discard(directory);
        List files = new ArrayList();
        for (int i = 0; i < manuscript.files(); i++) {
            StoredFile stored = store.store(
                    directory + "/" + manuscript.name(i), manuscript.file(i));
            RevisionFile file = new RevisionFile();
            file.setWorkNo(work.getWorkNo());
            file.setRevisionNo(revision.getRevisionNo());
            file.setName(manuscript.name(i));
            file.setPath(stored.getPath());
            file.setLength(stored.getLength());
            file.setSha1(stored.getSha1());
            files.add(file);
        }
        session.update("revision.insert", revision);
        for (int i = 0; i < manuscript.authors().size(); i++) {
            BylineEntry given = (BylineEntry) manuscript.authors().get(i);
            BylineEntry entry = new BylineEntry();
            entry.setWorkNo(work.getWorkNo());
            entry.setRevisionNo(revision.getRevisionNo());
            entry.setPlace(given.getPlace());
            entry.setName(given.getName().trim());
            entry.setAffiliation(given.getAffiliation());
            session.update("byline.insert", entry);
        }
        for (int i = 0; i < files.size(); i++) {
            session.update("file.insert", files.get(i));
        }
    }

    private static Work read(DatabaseSession session, String handle) {
        Work asked = new Work();
        asked.setHandle(handle);
        Work work = (Work) session.queryOne("work.byHandle", asked,
                                            Work.class);
        if (work == null) {
            return null;
        }
        work.getRevisions().addAll(
                session.query("revision.ofWork", work, Revision.class));
        List byline = session.query("byline.ofWork", work, BylineEntry.class);
        for (int i = 0; i < byline.size(); i++) {
            BylineEntry entry = (BylineEntry) byline.get(i);
            revision(work, entry.getRevisionNo()).getByline().add(entry);
        }
        List files = session.query("file.ofWork", work, RevisionFile.class);
        for (int i = 0; i < files.size(); i++) {
            RevisionFile file = (RevisionFile) files.get(i);
            revision(work, file.getRevisionNo()).getFiles().add(file);
        }
        work.getHistory().addAll(
                session.query("event.ofWork", work, WorkEvent.class));
        return work;
    }

    private static Revision revision(Work work, int revisionNo) {
        for (int i = 0; i < work.getRevisions().size(); i++) {
            Revision revision = (Revision) work.getRevisions().get(i);
            if (revision.getRevisionNo() == revisionNo) {
                return revision;
            }
        }
        throw new IllegalStateException(work.getHandle() + " has no revision "
                + revisionNo + ", yet something is stored as part of it");
    }

    // And this before one.

    private static void check(Manuscript manuscript) {
        String title = manuscript.getTitle();
        if (title == null || title.trim().length() == 0) {
            throw new IllegalArgumentException(
                    "a manuscript must have a title");
        }
        tooLong("title", title, LONGEST_TITLE);
        if (manuscript.getAbstract() != null) {
            tooLong("abstract", manuscript.getAbstract(), LONGEST_ABSTRACT);
        }
        if (manuscript.authors().isEmpty()) {
            throw new IllegalArgumentException(
                    "a manuscript must have an author");
        }
        for (int i = 0; i < manuscript.authors().size(); i++) {
            String name = ((BylineEntry) manuscript.authors().get(i))
                    .getName();
            if (name == null || name.trim().length() == 0) {
                throw new IllegalArgumentException("author " + (i + 1)
                                                   + " has no name");
            }
        }
        if (manuscript.files() == 0) {
            throw new IllegalArgumentException(
                    "a manuscript must have a file");
        }
        List names = new ArrayList();
        for (int i = 0; i < manuscript.files(); i++) {
            String name = manuscript.name(i);
            if (name == null || !FileStore.isName(name)) {
                throw new IllegalArgumentException("\"" + name
                        + "\" cannot be the name of a file");
            }
            if (names.contains(name)) {
                throw new IllegalArgumentException(
                        "there are two files called " + name);
            }
            names.add(name);
        }
    }

    private static void tooLong(String what, String text, int most) {
        if (text.length() > most) {
            throw new IllegalArgumentException("the " + what + " has "
                    + text.length() + " characters; " + most
                    + " is the most");
        }
    }

    /** A number in at least four digits. */
    private static String digits(int number) {
        String digits = String.valueOf(number);
        while (digits.length() < 4) {
            digits = "0" + digits;
        }
        return digits;
    }
}
