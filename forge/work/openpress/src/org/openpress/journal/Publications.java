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

import org.openpress.account.Account;
import org.openpress.work.BylineEntry;
import org.openpress.work.Work;
import org.openpress.work.WorkEvent;
import org.openpress.work.Works;

/**
 * The articles of the journals: works published, each in the issue
 * that was open on the day (note PUBLISH-1, whose sections these
 * are).  Its statements are those of Issues.
 * (com.iterator.sql.Work, a transaction's piece of work, is written
 * in full here: Work is the paper.)
 *
 * <pre>
 *     if (publications.mayPublish(editor, work)
 *             &amp;&amp; publications.destination(work) != null) {
 *         publications.publish(editor, work);  // and a letter
 *     }
 * </pre>
 */
public class Publications {

    private Database database;
    private JobQueue mail = new JobQueue("mail");

    public Publications(Database database) {
        this.database = database;
    }

    /**
     * Whether the holder of the account may publish the work: one of
     * the editors of the work, once it has been passed for press
     * (4.1).
     *
     * @param account null for nobody signed in
     */
    public boolean mayPublish(final Account account, final Work work) {
        if (account == null) {
            return false;
        }
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Work held = Works.lock(session, work.getHandle());
                return new Boolean(held != null
                        && mayPublish(session, account, held));
            }
        });
        return may.booleanValue();
    }

    /**
     * The issue in which the work would be published: the open issue
     * of its journal; null while that has none (4.3).
     */
    public Issue destination(final Work work) {
        return (Issue) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Submission submission = Submissions.ofWork(session,
                                                           work.getWorkNo());
                if (submission == null) {
                    return null;
                }
                List all = Issues.ofJournal(session,
                                            submission.getJournalNo());
                return all.isEmpty() ? null : all.get(0);
            }
        });
    }

    /**
     * Publishes a work for the holder of the account: makes it an
     * article of the open issue of its journal with the next number
     * in the volume, records it in the history of the work, and
     * tells its author (4.4).
     *
     * @return the article; null, with nothing stored, if they may
     *         not publish it or no issue is open
     */
    public Article publish(final Account editor, final Work work) {
        if (editor == null) {
            return null;
        }
        return (Article) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                // Of two at once the second waits here, and then
                // finds it published (4.5).
                Work held = Works.lock(session, work.getHandle());
                if (held == null || !mayPublish(session, editor, held)) {
                    return null;
                }
                Submission submission = Submissions.ofWork(session,
                                                           held.getWorkNo());
                // The numbers of a volume are given one at a time.
                Journal journal = new Journal();
                journal.setJournalNo(submission.getJournalNo());
                session.queryOne("issue.hold", journal, Journal.class);
                List all = Issues.ofJournal(session,
                                            submission.getJournalNo());
                if (all.isEmpty()) {
                    return null;
                }
                Issue open = (Issue) all.get(0);
                Passing passing = Passings.ofWork(session, held.getWorkNo());
                Article article = new Article();
                article.setWorkNo(held.getWorkNo());
                article.setIssueNo(open.getIssueNo());
                article.setJournalNo(open.getJournalNo());
                article.setVolume(open.getVolume());
                article.setRevisionNo(passing.getRevisionNo());
                article.setTypesettingNo(passing.getTypesettingNo());
                article.setPublishedBy(editor.getPersonNo());
                article.setArticle(((Article) session.queryOne(
                        "article.inVolume", article, Article.class))
                        .getArticle() + 1);
                session.update("article.insert", article);
                Works.record(session, held, WorkEvent.PUBLISHED,
                             Work.PUBLISHED, editor.getPersonNo());
                Article published = ofWork(session, held.getWorkNo());

                Decision of = new Decision();
                of.setWorkNo(held.getWorkNo());
                Account author = (Account) session.queryOne(
                        "decision.author", of, Account.class);
                Map letter = new HashMap();
                letter.put("message", "article-published");
                letter.put("to", author.getAddress());
                letter.put("name", submission.getSubmitter());
                letter.put("journal", published.getJournalTitle());
                letter.put("title", published.getTitle());
                letter.put("handle", published.getHandle());
                letter.put("citation", published.getCitation());
                Job job = new Job();
                job.writeBody(letter);
                mail.put(session, job);
                return published;
            }
        });
    }

    /** The article a work was published as; null if it was not (5.1). */
    public Article ofWork(final int workNo) {
        return (Article) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return ofWork(session, workNo);
            }
        });
    }

    /** The articles of an issue in the order of their numbers (6.3). */
    public List ofIssue(final int issueNo) {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Article asked = new Article();
                asked.setIssueNo(issueNo);
                List articles = session.query("article.ofIssue", asked,
                                              Article.class);
                for (int i = 0; i < articles.size(); i++) {
                    withAuthors(session, (Article) articles.get(i));
                }
                return articles;
            }
        });
    }

    // Within a transaction of the caller's.

    public static Article ofWork(DatabaseSession session, int workNo) {
        Article asked = new Article();
        asked.setWorkNo(workNo);
        Article article = (Article) session.queryOne("article.ofWork", asked,
                                                     Article.class);
        return article == null ? null : withAuthors(session, article);
    }

    private static boolean mayPublish(DatabaseSession session,
                                      Account account, Work held) {
        return Work.PASSED.equals(held.getState())
               && Reviews.mayAsk(session, account, held);
    }

    /**
     * The article with its authors in one line, A, B and C, and with
     * how often it has been corrected (CORRECT-1, 5.5) and whether
     * it has been retracted (RETRACT-1, 4.4) or its text is
     * withheld (WITHHOLD-1, 5.2).
     */
    private static Article withAuthors(DatabaseSession session,
                                       Article article) {
        article.setCorrections(Corrections.published(session,
                                                     article.getWorkNo()));
        article.setRetracted(Retractions.ofWork(session,
                article.getWorkNo()) != null);
        article.setWithheld(Withholdings.ofWork(session,
                article.getWorkNo()) != null);
        List byline = session.query("article.authors", article,
                                    BylineEntry.class);
        StringBuffer authors = new StringBuffer();
        for (int i = 0; i < byline.size(); i++) {
            if (i > 0) {
                authors.append(i == byline.size() - 1 ? " and " : ", ");
            }
            authors.append(((BylineEntry) byline.get(i)).getName());
            article.getNames().add(((BylineEntry) byline.get(i)).getName());
        }
        article.setAuthors(authors.toString());
        return article;
    }
}
