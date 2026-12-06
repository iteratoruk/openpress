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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.StatementFile;

import org.openpress.Tables;
import org.openpress.account.Account;

/**
 * The issues of the journals (note PUBLISH-1, whose sections these
 * are).  The latest issue of a journal is its open issue; opening
 * the next closes it.
 *
 * <pre>
 *     if (issues.mayOpen(editor, journal)
 *             &amp;&amp; issues.objections(journal, next, year).isEmpty()) {
 *         issues.open(editor, journal, next, year);
 *     }
 * </pre>
 */
public class Issues {

    /** The next issue of the same volume (3.2). */
    public static final String NEXT_ISSUE = "issue";

    /** Issue 1 of the next volume (3.2). */
    public static final String NEXT_VOLUME = "volume";

    private Database database;

    public Issues(Database database) {
        this.database = database;
    }

    /**
     * The statements this and Publications need, for the mapper of
     * their database, which must have those of the journals, the
     * decisions and the passings too.
     */
    public static StatementFile statements() {
        return Tables.file(Issues.class, "issues.sql");
    }

    /**
     * Whether the holder of the account may open an issue of the
     * journal: its editors, whatever they have written for it (3.1).
     *
     * @param account null for nobody signed in
     */
    public boolean mayOpen(final Account account, final Journal journal) {
        if (account == null || journal == null) {
            return false;
        }
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(isEditor(session, account,
                                            journal.getJournalNo()));
            }
        });
        return may.booleanValue();
    }

    /** The open issue of a journal; null while it has none (2). */
    public Issue current(int journalNo) {
        List all = ofJournal(journalNo);
        return all.isEmpty() ? null : (Issue) all.get(0);
    }

    /**
     * The issues of a journal, the latest first, each with how many
     * articles it has (6.2).
     */
    public List ofJournal(final int journalNo) {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return ofJournal(session, journalNo);
            }
        });
    }

    /**
     * The issue of that number in that volume of the journal with
     * that code; null if there is none (6.3).
     */
    public Issue numbered(final String code, final int volume,
                          final int issue) {
        return (Issue) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Journal journal = Journals.named(session, code);
                if (journal == null) {
                    return null;
                }
                List all = ofJournal(session, journal.getJournalNo());
                for (int i = 0; i < all.size(); i++) {
                    Issue one = (Issue) all.get(i);
                    if (one.getVolume() == volume
                            && one.getIssue() == issue) {
                        return one;
                    }
                }
                return null;
            }
        });
    }

    /**
     * What is wrong with the next issue of a journal as it was asked
     * for: words for the editor under "next" and "year".  Empty when
     * all is in order (3.2, 3.3).
     *
     * @param next NEXT_ISSUE or NEXT_VOLUME; not looked at for the
     *        first issue of a journal
     * @param year the year it is to bear, as typed
     */
    public Map objections(Journal journal, String next, String year) {
        return objections(current(journal.getJournalNo()), next, year);
    }

    /**
     * Opens the next issue of a journal for the holder of the
     * account, which closes the one before it (3.4).
     *
     * @return the issue; null, with nothing stored, if they are not
     *         one of its editors
     * @exception IllegalArgumentException if it is not in order
     */
    public Issue open(final Account editor, final Journal journal,
                      final String next, final String year) {
        if (editor == null) {
            return null;
        }
        return (Issue) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                if (!isEditor(session, editor, journal.getJournalNo())) {
                    return null;
                }
                // Of two opened at once the second waits here, and is
                // then the issue after the first.
                session.queryOne("issue.hold", journal, Journal.class);
                List all = ofJournal(session, journal.getJournalNo());
                Issue before = all.isEmpty() ? null : (Issue) all.get(0);
                Map objections = objections(before, next, year);
                if (!objections.isEmpty()) {
                    throw new IllegalArgumentException(
                            "the issue is not in order: " + objections);
                }
                Issue opened = new Issue();
                opened.setJournalNo(journal.getJournalNo());
                opened.setYear(year(year));
                opened.setOpenedBy(editor.getPersonNo());
                if (before == null) {
                    opened.setVolume(1);
                    opened.setIssue(1);
                } else if (NEXT_VOLUME.equals(next)) {
                    opened.setVolume(before.getVolume() + 1);
                    opened.setIssue(1);
                } else {
                    opened.setVolume(before.getVolume());
                    opened.setIssue(before.getIssue() + 1);
                }
                session.update("issue.insert", opened);
                return ofJournal(session, journal.getJournalNo()).get(0);
            }
        });
    }

    // Within a transaction of the caller's.

    static List ofJournal(DatabaseSession session, int journalNo) {
        Issue asked = new Issue();
        asked.setJournalNo(journalNo);
        List all = session.query("issue.ofJournal", asked, Issue.class);
        for (int i = 0; i < all.size(); i++) {
            Issue one = (Issue) all.get(i);
            one.setArticles(((Issue) session.queryOne("issue.articles", one,
                                                      Issue.class))
                            .getArticles());
            one.setOpen(i == 0);
        }
        return all;
    }

    private static boolean isEditor(DatabaseSession session, Account account,
                                    int journalNo) {
        Editor asked = new Editor();
        asked.setJournalNo(journalNo);
        asked.setPersonNo(account.getPersonNo());
        return session.queryOne("editor.one", asked, Editor.class) != null;
    }

    private static Map objections(Issue before, String next, String year) {
        Map objections = new HashMap();
        if (before != null && !NEXT_ISSUE.equals(next)
                && !NEXT_VOLUME.equals(next)) {
            objections.put("next", "Please say which of the two it is to"
                                   + " be.");
        }
        int given = year(year);
        if (given < 0) {
            objections.put("year", "Please give the year the issue is to"
                                   + " bear, in four digits.");
        } else if (before != null && given < before.getYear()) {
            objections.put("year", "That is before the year of the issue"
                    + " before it, which is " + before.getYear() + ".");
        }
        return objections;
    }

    /** A year of four digits as typed; -1 if it is none. */
    private static int year(String typed) {
        String text = typed == null ? "" : typed.trim();
        if (text.length() != 4 || text.charAt(0) == '0') {
            return -1;
        }
        for (int i = 0; i < 4; i++) {
            if (text.charAt(i) < '0' || text.charAt(i) > '9') {
                return -1;
            }
        }
        return Integer.parseInt(text);
    }
}
