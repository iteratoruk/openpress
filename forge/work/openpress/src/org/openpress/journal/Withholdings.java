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

import com.iterator.queue.Job;
import com.iterator.queue.JobQueue;
import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.StatementFile;

import org.openpress.Tables;
import org.openpress.account.Account;
import org.openpress.work.Work;
import org.openpress.work.WorkEvent;
import org.openpress.work.Works;

/**
 * The texts of articles that the press withholds because the law
 * requires it: the article keeps its place and its citation, and a
 * statement of the press stands where its text was (note WITHHOLD-1,
 * whose sections these are).  It is done from the shell, as a
 * journal is founded:
 *
 * <pre>
 *     java com.iterator.container.Command /etc/openpress/web \
 *         withholdings withhold 1999.1/0001 'The text of ...'
 * </pre>
 *
 * (com.iterator.sql.Work, a transaction's piece of work, is written
 * in full here: Work is the paper.)
 */
public class Withholdings {

    /** The longest statement, in characters (3.2). */
    static final int LONGEST_STATEMENT = 2000;

    private Database database;
    private JobQueue mail = new JobQueue("mail");

    public Withholdings(Database database) {
        this.database = database;
    }

    /**
     * The statements this needs, for the mapper of its database,
     * which must have those of the works, the decisions and the
     * journals too.
     */
    public static StatementFile statements() {
        return Tables.file(Withholdings.class, "withholdings.sql");
    }

    /**
     * Withholds the text of an article from now on, puts the
     * statement of the press in its place, and tells the author and
     * the editors of the work (3.3, 3.4).
     *
     * @param handle the handle of the work, as 1999.1/0001
     * @param statement what the press says in the place of the text
     * @exception IllegalArgumentException with words for the person
     *            at the shell, and nothing stored, if there is no
     *            such work, it is not published, its text is
     *            withheld already, or the statement will not do
     *            (3.2)
     */
    public void withhold(final String handle, String statement) {
        final String kept = Reviews.kept(statement);
        if (kept.length() == 0) {
            throw new IllegalArgumentException("a statement is published"
                    + " in the place of the text: say why it is withheld");
        }
        if (kept.length() > LONGEST_STATEMENT) {
            throw new IllegalArgumentException("a statement is at most "
                    + LONGEST_STATEMENT + " characters, and this is "
                    + kept.length());
        }
        database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Work held = handle == null ? null
                        : Works.lock(session, handle);
                if (held == null) {
                    throw new IllegalArgumentException("there is no work "
                                                       + handle);
                }
                if (!Work.PUBLISHED.equals(held.getState())) {
                    throw new IllegalArgumentException(handle + " is not"
                            + " published: only the text of an article is"
                            + " withheld");
                }
                if (ofWork(session, held.getWorkNo()) != null) {
                    throw new IllegalArgumentException("the text of "
                            + handle + " is withheld already");
                }
                Withholding withholding = new Withholding();
                withholding.setWorkNo(held.getWorkNo());
                withholding.setStatement(kept);
                session.update("withholding.insert", withholding);
                // Still an article of its issue, and nobody's act
                // but the press's (3.3).
                Works.record(session, held, WorkEvent.WITHHELD,
                             Work.PUBLISHED);

                Submission submission = Submissions.ofWork(session,
                                                           held.getWorkNo());
                Decision of = new Decision();
                of.setWorkNo(held.getWorkNo());
                Account author = (Account) session.queryOne(
                        "decision.author", of, Account.class);
                Map letter = about(submission);
                letter.put("to", author.getAddress());
                letter.put("name", submission.getSubmitter());
                letter.put("yours", "yes");
                queue(session, letter);
                List editors = Journals.editors(session,
                                                submission.getJournalNo());
                for (int i = 0; i < editors.size(); i++) {
                    Editor editor = (Editor) editors.get(i);
                    // Told already, as its author.
                    if (editor.getPersonNo() == submission.getPersonNo()) {
                        continue;
                    }
                    letter = about(submission);
                    letter.put("to", editor.getAddress());
                    letter.put("name", editor.getName());
                    letter.put("yours", "no");
                    queue(session, letter);
                }
                return null;
            }
        });
    }

    /**
     * The withholding of a work's text, with the statement that
     * anybody reads in its place; null if it is not withheld (4.2).
     */
    public Withholding ofWork(final int workNo) {
        return (Withholding) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return ofWork(session, workNo);
            }
        });
    }

    // Within a transaction of the caller's.

    static Withholding ofWork(DatabaseSession session, int workNo) {
        Withholding asked = new Withholding();
        asked.setWorkNo(workNo);
        return (Withholding) session.queryOne("withholding.ofWork", asked,
                                              Withholding.class);
    }

    private static Map about(Submission submission) {
        Map letter = new HashMap();
        letter.put("message", "article-withheld");
        letter.put("journal", submission.getJournalTitle());
        letter.put("title", submission.getTitle());
        letter.put("handle", submission.getHandle());
        return letter;
    }

    private void queue(DatabaseSession session, Map letter) {
        Job job = new Job();
        job.writeBody(letter);
        mail.put(session, job);
    }
}
