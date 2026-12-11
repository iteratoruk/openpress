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
package org.openpress.identity;

import java.util.ArrayList;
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
import org.openpress.account.Person;
import org.openpress.journal.Article;
import org.openpress.journal.Publications;
import org.openpress.journal.Reviews;
import org.openpress.journal.Submission;
import org.openpress.journal.Submissions;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The persons who wrote the articles the press publishes (note
 * doc/identity.txt, IDENT-1): the editors of a published work say
 * which person each name of its byline is.
 *
 * <pre>
 *     if (identities.mayIdentify(editor, work)
 *             &amp;&amp; identities.objections(work, "1", Identities.NEW,
 *                                       null, "Miles McCarthy").isEmpty()) {
 *         identities.identify(editor, work, "1", Identities.NEW, null,
 *                             "Miles McCarthy");
 *     }
 * </pre>
 */
public class Identities {

    /** The choices of 4.3. */
    public static final String SUBMITTER = "submitter";
    public static final String HANDLE = "handle";
    public static final String NEW = "new";
    public static final String NOBODY = "nobody";

    /** The longest name of a person, in characters (4.3). */
    private static final int LONGEST_NAME = 200;

    private Database database;
    private String prefix;
    private JobQueue mail = new JobQueue("mail");

    /**
     * @param prefix the naming authority's part of the handle of
     *               every person, which is not that of the works
     *               (3.2)
     */
    public Identities(Database database, String prefix) {
        this.database = database;
        this.prefix = prefix;
    }

    /**
     * The statements this needs, for the mapper of its database,
     * which must have those of the accounts, the works, the
     * journals, the decisions and the issues too.
     */
    public static StatementFile statements() {
        return Tables.file(Identities.class, "identities.sql");
    }

    /**
     * Whether the holder of the account may say who the authors of
     * the work are: one of the editors of the work, once it is
     * published (4.2).
     *
     * @param account null for nobody signed in
     */
    public boolean mayIdentify(final Account account, final Work work) {
        if (account == null || work == null) {
            return false;
        }
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(mayIdentify(session, account, work));
            }
        });
        return may.booleanValue();
    }

    /**
     * The attributions of a work, each an Attribution, in the order
     * of the byline; none for a work that is not published (4.1).
     */
    public List attributions(final Work work) {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return attributions(session, work.getWorkNo());
            }
        });
    }

    /**
     * What is wrong with an identification as an editor typed it:
     * words for the editor under "place", "who", "handle" and
     * "name".  Empty when it will do (4.3, 4.4).
     */
    public Map objections(final Work work, final String place,
                          final String who, final String handle,
                          final String name) {
        return (Map) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return objections(session, work, place, who, handle, name);
            }
        });
    }

    /**
     * Identifies the name at a place of the byline of a published
     * work for one of the editors of the work (4.3 to 4.7).
     *
     * @return the identification; null, with nothing stored, if
     *         they may not identify it (4.2)
     * @exception IllegalArgumentException if it will not do (4.4)
     */
    public Identification identify(final Account editor, final Work work,
                                   final String place, final String who,
                                   final String handle, final String name) {
        if (editor == null || work == null) {
            return null;
        }
        return (Identification) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                // Two editors at once: the second waits here and is
                // judged by what the first has done.
                Work held = Works.lock(session, work.getHandle());
                if (held == null || !mayIdentify(session, editor, held)) {
                    return null;
                }
                Map objections = objections(session, held, place, who,
                                            handle, name);
                if (!objections.isEmpty()) {
                    throw new IllegalArgumentException(
                            "the identification is not in order: "
                            + objections);
                }
                Submission submission = Submissions.ofWork(session,
                                                           held.getWorkNo());
                Attribution attribution = at(
                        attributions(session, held.getWorkNo()), place);
                PersonRecord person = null;
                if (SUBMITTER.equals(who)) {
                    person = withHandle(session, submission.getPersonNo());
                } else if (HANDLE.equals(who)) {
                    person = byHandle(session, handle.trim());
                } else if (NEW.equals(who)) {
                    Person made = (Person) session.queryOne(
                            "person.nextNumber", null, Person.class);
                    made.setName(name.trim());
                    session.update("person.insert", made);
                    person = withHandle(session, made.getPersonNo());
                }
                Identification made = (Identification) session.queryOne(
                        "identification.nextNumber", null,
                        Identification.class);
                made.setWorkNo(attribution.getWorkNo());
                made.setRevisionNo(attribution.getRevisionNo());
                made.setPlace(attribution.getPlace());
                made.setPersonNo(person == null ? null
                        : new Integer(person.getPersonNo()));
                made.setMadeBy(editor.getPersonNo());
                session.update("identification.insert", made);
                // Whoever has an account is told, unless it is their
                // own doing (4.7).
                if (person != null
                        && person.getPersonNo() != editor.getPersonNo()) {
                    Account theirs = (Account) session.queryOne(
                            "identification.account", person, Account.class);
                    if (theirs != null) {
                        Person asked = new Person();
                        asked.setPersonNo(editor.getPersonNo());
                        Map letter = new HashMap();
                        letter.put("message", "person-identified");
                        letter.put("to", theirs.getAddress());
                        letter.put("name", person.getName());
                        letter.put("written", attribution.getName());
                        letter.put("title", submission.getTitle());
                        letter.put("journal", submission.getJournalTitle());
                        letter.put("handle", submission.getHandle());
                        letter.put("person", person.getHandle());
                        letter.put("editor", ((Person) session.queryOne(
                                "person.byNumber", asked,
                                Person.class)).getName());
                        Job job = new Job();
                        job.writeBody(letter);
                        mail.put(session, job);
                    }
                }
                return made;
            }
        });
    }

    /** The person of a handle; null if the handle was never given. */
    public PersonRecord person(final String handle) {
        if (handle == null) {
            return null;
        }
        return (PersonRecord) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return byHandle(session, handle);
            }
        });
    }

    /**
     * The published articles with a place that is now identified
     * with the person, each an org.openpress.journal.Article, the
     * latest published first (6.1).
     */
    public List articlesOf(final PersonRecord person) {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                List found = session.query("identification.articles", person,
                                           Article.class);
                List articles = new ArrayList();
                for (int i = 0; i < found.size(); i++) {
                    articles.add(Publications.ofWork(session,
                            ((Article) found.get(i)).getWorkNo()));
                }
                return articles;
            }
        });
    }

    // Within a transaction of the caller's.

    private static boolean mayIdentify(DatabaseSession session,
                                       Account account, Work work) {
        return Reviews.mayAsk(session, account, work)
               && Publications.ofWork(session, work.getWorkNo()) != null;
    }

    private static List attributions(DatabaseSession session, int workNo) {
        Attribution asked = new Attribution();
        asked.setWorkNo(workNo);
        List attributions = session.query("attribution.ofArticle", asked,
                                          Attribution.class);
        List standing = session.query("identification.standing", asked,
                                      Identification.class);
        for (int i = 0; i < standing.size(); i++) {
            Identification made = (Identification) standing.get(i);
            Attribution attribution = at(attributions,
                                         String.valueOf(made.getPlace()));
            if (made.getPersonNo() == null || attribution == null) {
                continue;
            }
            PersonRecord asking = new PersonRecord();
            asking.setPersonNo(made.getPersonNo().intValue());
            PersonRecord person = (PersonRecord) session.queryOne(
                    "personRecord.byNumber", asking, PersonRecord.class);
            attribution.setPersonNo(made.getPersonNo());
            attribution.setPersonName(person.getName());
            attribution.setHandle(person.getHandle());
        }
        return attributions;
    }

    /** The attribution at a place as it was typed; null if none. */
    private static Attribution at(List attributions, String place) {
        for (int i = 0; i < attributions.size(); i++) {
            Attribution attribution = (Attribution) attributions.get(i);
            if (String.valueOf(attribution.getPlace()).equals(place)) {
                return attribution;
            }
        }
        return null;
    }

    private static Map objections(DatabaseSession session, Work work,
                                  String place, String who, String handle,
                                  String name) {
        Map objections = new HashMap();
        List attributions = attributions(session, work.getWorkNo());
        Attribution attribution = at(attributions, place);
        if (attribution == null) {
            objections.put("place",
                           "This article has no author at that place.");
            return objections;
        }
        Integer personNo = null;
        if (SUBMITTER.equals(who)) {
            personNo = new Integer(Submissions.ofWork(session,
                    work.getWorkNo()).getPersonNo());
        } else if (HANDLE.equals(who)) {
            String typed = handle == null ? "" : handle.trim();
            PersonRecord person = byHandle(session, typed);
            if (typed.length() == 0) {
                objections.put("handle",
                               "Please give the handle of the person.");
            } else if (person == null) {
                objections.put("handle", "No person here has that handle.");
            } else {
                personNo = new Integer(person.getPersonNo());
            }
        } else if (NEW.equals(who)) {
            int length = name == null ? 0 : name.trim().length();
            if (length == 0) {
                objections.put("name", "Please write the person's name.");
            } else if (length > LONGEST_NAME) {
                objections.put("name", "That is too long for us: "
                        + LONGEST_NAME + " characters is the most.");
            }
        } else if (NOBODY.equals(who)) {
            if (attribution.getPersonNo() == null) {
                objections.put("who", "This author is identified with"
                                      + " nobody as it is.");
            }
        } else {
            objections.put("who", "Please say who this author is.");
        }
        if (personNo != null) {
            for (int i = 0; i < attributions.size(); i++) {
                Attribution other = (Attribution) attributions.get(i);
                if (!personNo.equals(other.getPersonNo())) {
                    continue;
                }
                objections.put("who", other == attribution
                        ? "This author is identified with that person"
                          + " already."
                        : "That person is identified with another author"
                          + " of this article.");
            }
        }
        return objections;
    }

    private static PersonRecord byHandle(DatabaseSession session,
                                         String handle) {
        PersonRecord asked = new PersonRecord();
        asked.setHandle(handle);
        return (PersonRecord) session.queryOne("personRecord.byHandle",
                                               asked, PersonRecord.class);
    }

    /** The record of a person, who is given a handle if they lack one. */
    private PersonRecord withHandle(DatabaseSession session, int personNo) {
        PersonRecord asked = new PersonRecord();
        asked.setPersonNo(personNo);
        PersonRecord person = (PersonRecord) session.queryOne(
                "personRecord.byNumber", asked, PersonRecord.class);
        if (person == null) {
            PersonRecord next = (PersonRecord) session.queryOne(
                    "personHandle.nextNumber", null, PersonRecord.class);
            asked.setHandle(prefix + "/" + digits(next.getNumber()));
            session.update("personHandle.insert", asked);
            person = (PersonRecord) session.queryOne(
                    "personRecord.byNumber", asked, PersonRecord.class);
        }
        return person;
    }

    private static String digits(int number) {
        String digits = String.valueOf(number);
        while (digits.length() < 4) {
            digits = "0" + digits;
        }
        return digits;
    }
}
