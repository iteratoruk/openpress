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
package org.openpress.journal;

import java.util.List;

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.StatementFile;
import com.iterator.sql.Work;

import org.openpress.Tables;

/**
 * Journals and their editors (note SUBMIT-1, 3).  Founding and
 * appointing are done from the shell, through
 * com.iterator.container.Command.
 */
public class Journals {

    private static final int LONGEST_CODE = 20;
    private static final int LONGEST_TITLE = 200;

    private Database database;

    public Journals(Database database) {
        this.database = database;
    }

    /** The statements this needs, for the mapper of its database. */
    public static StatementFile statements() {
        return Tables.file(Journals.class, "journals.sql");
    }

    /**
     * Founds a journal (3.1).
     *
     * @exception IllegalArgumentException if the code or title will
     *            not do, or the code is taken; the message says why
     */
    public void found(String code, String title) {
        if (!isCode(code)) {
            throw new IllegalArgumentException("a code is one to "
                    + LONGEST_CODE + " small letters, digits and hyphens,"
                    + " beginning with a letter: not \"" + code + "\"");
        }
        if (title == null || title.trim().length() == 0) {
            throw new IllegalArgumentException("a journal needs a title");
        }
        if (title.trim().length() > LONGEST_TITLE) {
            throw new IllegalArgumentException("a title is at most "
                    + LONGEST_TITLE + " characters");
        }
        final Journal journal = new Journal();
        journal.setCode(code);
        journal.setTitle(title.trim());
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                if (session.queryOne("journal.byCode", journal,
                                     Journal.class) != null) {
                    throw new IllegalArgumentException("there is a journal "
                            + journal.getCode() + " already");
                }
                session.update("journal.insert", journal);
                return null;
            }
        });
    }

    /**
     * Makes the person of the account of that address an editor of
     * the journal (3.2).  Appointing an editor again does nothing.
     *
     * @exception IllegalArgumentException if there is no such
     *            journal or no active account of that address
     */
    public void appoint(final String code, final String address) {
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                Journal journal = named(session, code);
                if (journal == null) {
                    throw new IllegalArgumentException("there is no journal "
                                                       + code);
                }
                Editor asked = new Editor();
                asked.setAddress(address.toLowerCase());
                Editor editor = (Editor) session.queryOne("editor.account",
                        asked, Editor.class);
                if (editor == null) {
                    throw new IllegalArgumentException("there is no active"
                            + " account of the address " + address);
                }
                editor.setJournalNo(journal.getJournalNo());
                if (session.queryOne("editor.one", editor,
                                     Editor.class) == null) {
                    session.update("editor.insert", editor);
                }
                return null;
            }
        });
    }

    /** The journal of that code, or null. */
    public Journal named(final String code) {
        return (Journal) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return named(session, code);
            }
        });
    }

    /** Every journal, in order of title. */
    public List all() {
        return (List) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return session.query("journal.all", null, Journal.class);
            }
        });
    }

    /** Whether the person is an editor of the journal. */
    public boolean isEditor(int personNo, int journalNo) {
        final Editor asked = new Editor();
        asked.setPersonNo(personNo);
        asked.setJournalNo(journalNo);
        return database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return session.queryOne("editor.one", asked, Editor.class);
            }
        }) != null;
    }

    /** The journals the person edits, in order of title (EDITOR-1, 4). */
    public List editedBy(int personNo) {
        final Editor asked = new Editor();
        asked.setPersonNo(personNo);
        return (List) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return session.query("journal.editedBy", asked,
                                     Journal.class);
            }
        });
    }

    /** The editors of the journal, in order of name. */
    public List editors(int journalNo) {
        final Editor asked = new Editor();
        asked.setJournalNo(journalNo);
        return (List) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return editors(session, asked.getJournalNo());
            }
        });
    }

    // Within a transaction of the caller's, for Submissions.

    static Journal named(DatabaseSession session, String code) {
        Journal asked = new Journal();
        asked.setCode(code);
        return (Journal) session.queryOne("journal.byCode", asked,
                                          Journal.class);
    }

    public static List editors(DatabaseSession session, int journalNo) {
        Editor asked = new Editor();
        asked.setJournalNo(journalNo);
        return session.query("editor.ofJournal", asked, Editor.class);
    }

    private static boolean isCode(String code) {
        if (code == null || code.length() == 0
                || code.length() > LONGEST_CODE) {
            return false;
        }
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            boolean letter = c >= 'a' && c <= 'z';
            boolean other = (c >= '0' && c <= '9') || c == '-';
            if (!(letter || (i > 0 && other))) {
                return false;
            }
        }
        return true;
    }
}
