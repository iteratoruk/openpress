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

    /** The person whose claim of the name waits (IDENT-2, 4.3). */
    public static final String CLAIMANT = "claimant";

    /**
     * What an editor chooses to uphold an identification against
     * an objection; uphold() does it, not identify() (IDENT-2, 5.3).
     */
    public static final String UPHOLD = "uphold";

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
                // It is kept against the record that is named, and
                // read as the person that record is (IDENT-3, 3.6).
                Integer named = null;
                if (SUBMITTER.equals(who)) {
                    named = new Integer(submission.getPersonNo());
                } else if (HANDLE.equals(who)) {
                    named = new Integer(Records.raw(session,
                            handle.trim()).getPersonNo());
                } else if (CLAIMANT.equals(who)) {
                    named = new Integer(
                            attribution.getClaim().getPersonNo());
                } else if (NEW.equals(who)) {
                    Person made = (Person) session.queryOne(
                            "person.nextNumber", null, Person.class);
                    made.setName(name.trim());
                    session.update("person.insert", made);
                    named = new Integer(made.getPersonNo());
                }
                PersonRecord person = named == null ? null
                        : withHandle(session, named.intValue());
                Identification made = (Identification) session.queryOne(
                        "identification.nextNumber", null,
                        Identification.class);
                made.setWorkNo(attribution.getWorkNo());
                made.setRevisionNo(attribution.getRevisionNo());
                made.setPlace(attribution.getPlace());
                made.setPersonNo(named);
                made.setMadeBy(editor.getPersonNo());
                session.update("identification.insert", made);
                // A claim that waited on the name is answered by
                // this (IDENT-2, 4.3), and a claimant who is
                // confirmed has that letter and no other.
                boolean confirmed = attribution.getClaim() != null
                        && Claims.answer(session, mail, attribution, person,
                                         editor, submission);
                // An objection that waited on what stood before is
                // answered by it too: that is set aside (IDENT-2,
                // 5.3).
                if (attribution.getObjection() != null) {
                    Objections.answer(session, mail, attribution,
                            Objections.SET_ASIDE, null, editor, submission);
                }
                // Whoever has an account is told, unless it is their
                // own doing (4.7).
                if (person != null && !confirmed
                        && !person.isOf(editor.getPersonNo())) {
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
                        letter.put("place",
                                   String.valueOf(attribution.getPlace()));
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

    /**
     * Whether the holder of the account may propose who the authors
     * of the work are: its submitter, while it is accepted, passed
     * for press or published (IDENT-2, 3.1).
     */
    public boolean mayPropose(final Account account, final Work work) {
        if (account == null || work == null) {
            return false;
        }
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(Proposals.mayPropose(session, account,
                                                        work));
            }
        });
        return may.booleanValue();
    }

    /**
     * The names of the byline of the latest revision of a work,
     * each an Attribution with what is proposed of it (IDENT-2,
     * 3.2).
     */
    public List proposed(final Work work) {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Proposals.proposed(session, work);
            }
        });
    }

    /**
     * What is wrong with a proposal as the submitter typed it, as
     * objections() gives it for an editor (IDENT-2, 3.4).
     */
    public Map proposalObjections(final Work work, final String place,
                                  final String who, final String handle,
                                  final String name) {
        return (Map) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Proposals.objections(session, work, place, who,
                                            handle, name);
            }
        });
    }

    /**
     * Records what the submitter of a work proposes of the name at
     * a place of its byline (IDENT-2, 3).
     *
     * @return the proposal; null, with nothing stored, if they may
     *         not propose
     * @exception IllegalArgumentException if it will not do
     */
    public Proposal propose(final Account submitter, final Work work,
                            final String place, final String who,
                            final String handle, final String name) {
        if (submitter == null || work == null) {
            return null;
        }
        return (Proposal) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Work held = Works.lock(session, work.getHandle());
                if (!Proposals.mayPropose(session, submitter, held)) {
                    return null;
                }
                Map objections = Proposals.objections(session, held, place,
                                                      who, handle, name);
                if (!objections.isEmpty()) {
                    throw new IllegalArgumentException(
                            "the proposal is not in order: " + objections);
                }
                return Proposals.propose(session, submitter, held, place,
                                         who, handle, name);
            }
        });
    }

    /**
     * Why the holder of an account may not claim the name at a
     * place of the byline of a published work, in words for them;
     * null if they may (IDENT-2, 4.1).
     */
    public String claimObjection(final Account account, final Work work,
                                 final String place) {
        return (String) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Claims.objection(session, account, work, place);
            }
        });
    }

    /**
     * Records that the holder of an account says the name at a
     * place is theirs, and tells the editors of the work (IDENT-2,
     * 4.2).
     *
     * @return the claim; null, with nothing stored, for nobody
     *         signed in or a work that is not published
     * @exception IllegalArgumentException if they may not claim it
     */
    public Claim claim(final Account account, final Work work,
                       final String place) {
        if (account == null || work == null) {
            return null;
        }
        return (Claim) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Work held = Works.lock(session, work.getHandle());
                if (held == null || Publications.ofWork(session,
                        held.getWorkNo()) == null) {
                    return null;
                }
                String objection = Claims.objection(session, account, held,
                                                    place);
                if (objection != null) {
                    throw new IllegalArgumentException(objection);
                }
                return Claims.claim(session, mail, account, held, place);
            }
        });
    }

    /**
     * Why the holder of an account may not object to the
     * identification of the name at a place, in words for them;
     * null if they may (IDENT-2, 5.1, 5.4).
     */
    public String mayNotObject(final Account account, final Work work,
                               final String place) {
        if (account == null) {
            return "You are not identified with this author.";
        }
        return (String) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Objections.mayNot(session, account, work, place);
            }
        });
    }

    /**
     * What is wrong with the words of an objection, under "words";
     * empty when they will do, as none will (IDENT-2, 5.1).
     */
    public Map wordsObjections(String words) {
        return Objections.wordsObjections(words);
    }

    /**
     * Records that the person identified with the name at a place
     * says it is not them, stops the identification being shown and
     * tells the editors of the work (IDENT-2, 5.1 to 5.3).
     *
     * @return the objection; null, with nothing stored, for nobody
     *         signed in
     * @exception IllegalArgumentException if they may not object
     *            or the words will not do
     */
    public Objection object(final Account account, final Work work,
                            final String place, final String words) {
        if (account == null || work == null) {
            return null;
        }
        return (Objection) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Work held = Works.lock(session, work.getHandle());
                String objection = Objections.mayNot(session, account, held,
                                                     place);
                if (objection != null) {
                    throw new IllegalArgumentException(objection);
                }
                Map wrong = Objections.wordsObjections(words);
                if (!wrong.isEmpty()) {
                    throw new IllegalArgumentException(
                            "the objection is not in order: " + wrong);
                }
                return Objections.object(session, mail, account, held,
                                         place, words);
            }
        });
    }

    /**
     * The objection to the identification that stands at a place,
     * answered or not; null if there is none.
     */
    public Objection objectionAt(final Work work, final String place) {
        return (Objection) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Attribution attribution = at(attributions(session,
                        work.getWorkNo()), place);
                return attribution == null
                        || attribution.getIdentificationNo() == 0 ? null
                        : Objections.of(session,
                                attribution.getIdentificationNo());
            }
        });
    }

    /**
     * What is wrong with upholding the identification at a place,
     * under "who" or "reason" (IDENT-2, 5.3).
     */
    public Map upholdObjections(final Work work, final String place,
                                final String reason) {
        return (Map) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Objections.upholdObjections(session, work, place,
                                                   reason);
            }
        });
    }

    /**
     * Upholds the identification at a place against the objection
     * of the person, for one of the editors of the work, and tells
     * the person (IDENT-2, 5.3, 5.4).
     *
     * @return the objection as answered; null, with nothing stored,
     *         if they may not
     * @exception IllegalArgumentException if it will not do
     */
    public Objection uphold(final Account editor, final Work work,
                            final String place, final String reason) {
        if (editor == null || work == null) {
            return null;
        }
        return (Objection) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Work held = Works.lock(session, work.getHandle());
                if (held == null || !mayIdentify(session, editor, held)) {
                    return null;
                }
                Map wrong = Objections.upholdObjections(session, held,
                                                        place, reason);
                if (!wrong.isEmpty()) {
                    throw new IllegalArgumentException(
                            "it cannot be upheld so: " + wrong);
                }
                return Objections.answer(session, mail, at(attributions(
                        session, held.getWorkNo()), place),
                        Objections.UPHELD, reason.trim(), editor,
                        Submissions.ofWork(session, held.getWorkNo()));
            }
        });
    }

    /**
     * The record a handle was given to, whoever it has since been
     * stated to be; null if the handle was never given (IDENT-2,
     * 6).
     */
    public PersonRecord record(final String handle) {
        if (handle == null) {
            return null;
        }
        return (PersonRecord) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Records.raw(session, handle);
            }
        });
    }

    /**
     * Whether a record is one made without its person, which
     * somebody may yet claim: it has no account and is stated to be
     * nobody (IDENT-2, 6.1).
     */
    public boolean isUnclaimed(final PersonRecord record) {
        Boolean is = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(Records.isUnclaimed(session, record));
            }
        });
        return is.booleanValue();
    }

    /** The claim of a record that waits for an editor; null if none. */
    public RecordClaim recordClaim(final PersonRecord record) {
        return (RecordClaim) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Records.waiting(session, record);
            }
        });
    }

    /**
     * Why the holder of an account may not claim a record, in words
     * for them; null if they may (IDENT-2, 6.1).
     */
    public String recordClaimObjection(final Account account,
                                       final PersonRecord record) {
        return (String) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Records.objection(session, account, record);
            }
        });
    }

    /**
     * Records that the holder of an account says a record is
     * themselves, and tells the editors who may answer (IDENT-2,
     * 6.1, 6.2).
     *
     * @return the claim; null for nobody signed in
     * @exception IllegalArgumentException if they may not claim it
     */
    public RecordClaim claimRecord(final Account account,
                                   final PersonRecord record) {
        if (account == null || record == null) {
            return null;
        }
        return (RecordClaim) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                String objection = Records.objection(session, account,
                                                     record);
                if (objection != null) {
                    throw new IllegalArgumentException(objection);
                }
                return Records.claim(session, mail, account, record);
            }
        });
    }

    /**
     * Whether the holder of an account may answer the claim of a
     * record: an editor of a work in which it stands identified,
     * and not the claimant (IDENT-2, 6.2).
     */
    public boolean mayAnswerRecordClaim(final Account account,
                                        final PersonRecord record) {
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(Records.mayAnswer(session, account,
                                                     record));
            }
        });
        return may.booleanValue();
    }

    /**
     * Why the claim that waits on a record cannot be confirmed, in
     * words for the editor; null if it can.
     */
    public String confirmationObjection(final PersonRecord record) {
        return (String) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Records.confirmationObjection(session, record);
            }
        });
    }

    /**
     * Answers the claim that waits on a record.  To confirm is to
     * state that the record and the claimant are one person
     * (IDENT-2, 6.2).
     *
     * @return the claim as answered; null, with nothing stored, if
     *         none waits or they may not answer it
     * @exception IllegalArgumentException if it cannot be confirmed
     */
    public RecordClaim answerRecordClaim(final Account editor,
                                         final PersonRecord record,
                                         final boolean confirm) {
        return (RecordClaim) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                if (!Records.mayAnswer(session, editor, record)) {
                    return null;
                }
                String objection = confirm
                        ? Records.confirmationObjection(session, record)
                        : null;
                if (objection != null) {
                    throw new IllegalArgumentException(objection);
                }
                return Records.answer(session, mail, editor, record,
                                      confirm);
            }
        });
    }

    /**
     * The statements of sameness that stand among the records of a
     * person, each a Sameness with the names and handles of its two
     * records, the earliest first (IDENT-3, 3.1, 8.1).
     */
    public List sameness(final PersonRecord person) {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Records.standing(session, Records.members(session,
                        person.getPersonNo()));
            }
        });
    }

    /**
     * Whether the holder of an account is shown the statements of
     * sameness among the records of a person: an editor of a work
     * in which one of them stands identified, or the holder of an
     * account among them (IDENT-3, 8.2).
     */
    public boolean maySeeSameness(final Account account,
                                  final PersonRecord record) {
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(Records.maySee(session, account,
                                                  record));
            }
        });
        return may.booleanValue();
    }

    /**
     * Whether the holder of an account may state that a record is
     * one person with another: neither it nor any record it is
     * joined to has an account, and they are an editor of a work it
     * stands identified in (IDENT-3, 4.1).
     */
    public boolean mayJoin(final Account account,
                           final PersonRecord record) {
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(Records.mayJoin(session, account,
                                                   record));
            }
        });
        return may.booleanValue();
    }

    /**
     * Why an editor may not state that a record and the record of a
     * handle are one person, in words for them; null if they may
     * (IDENT-3, 4.2).
     */
    public String joinObjection(final Account editor,
                                final PersonRecord record,
                                final String handle) {
        return (String) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Records.joinObjection(session, editor, record,
                                             handle);
            }
        });
    }

    /**
     * States for an editor that a record and the record of a handle
     * are one person (IDENT-3, 4).
     *
     * @return the statement; null, with nothing stored, if they may
     *         not join this record to any
     * @exception IllegalArgumentException if it will not do (4.2)
     */
    public Sameness join(final Account editor, final PersonRecord record,
                         final String handle) {
        return (Sameness) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                if (!Records.mayJoin(session, editor, record)) {
                    return null;
                }
                String objection = Records.joinObjection(session, editor,
                                                         record, handle);
                if (objection != null) {
                    throw new IllegalArgumentException(objection);
                }
                return Records.state(session, record.getPersonNo(),
                        Records.raw(session, handle.trim()).getPersonNo(),
                        Records.EDITOR, null,
                        new Integer(editor.getPersonNo()));
            }
        });
    }

    /**
     * Whether the holder of an account may state that the two
     * records of a statement of sameness are two people: whoever
     * could have made the statement (IDENT-3, 7.2).
     */
    public boolean mayPart(final Account account, final int statementNo) {
        Boolean may = (Boolean) database.transact(
                new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return new Boolean(Records.mayPart(session, account,
                        Records.standing(session, statementNo)));
            }
        });
        return may.booleanValue();
    }

    /**
     * States that the two records of a statement of sameness are
     * two people, and tells whoever has an account among them
     * (IDENT-3, 7).
     *
     * @return the statement that stands no longer; null, with
     *         nothing stored, if it does not stand or they may not
     */
    public Sameness part(final Account account, final int statementNo) {
        return (Sameness) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Sameness same = Records.standing(session, statementNo);
                if (!Records.mayPart(session, account, same)) {
                    return null;
                }
                return Records.part(session, mail, account, same);
            }
        });
    }

    /**
     * For the press, from the shell: states that the records two
     * handles were given to are one person (IDENT-3, 6.1).
     *
     * @exception IllegalArgumentException with words for the shell
     *            if it is refused
     */
    public void join(final String handle, final String other) {
        database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                return Records.joinForPress(session, mail, handle, other);
            }
        });
    }

    /**
     * For the press, from the shell: states that the records two
     * handles were given to are two people, whoever said they were
     * one (IDENT-3, 6.2).
     *
     * @exception IllegalArgumentException with words for the shell
     *            if no statement that stands names the two
     */
    public void part(final String handle, final String other) {
        database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Records.partForPress(session, mail, handle, other);
                return null;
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
                List found = Records.articles(session,
                        Records.members(session, person.getPersonNo()));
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

    static List attributions(DatabaseSession session, int workNo) {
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
            if (attribution == null) {
                continue;
            }
            attribution.setIdentificationNo(made.getIdentificationNo());
            if (made.getPersonNo() == null) {
                continue;
            }
            // The one person, if the record that was named has
            // since been stated to be somebody (IDENT-2, 6.3).
            PersonRecord person = Records.canonical(session,
                    made.getPersonNo().intValue());
            attribution.setPersonNo(new Integer(person.getPersonNo()));
            attribution.setPersons(person.getMembers());
            attribution.setPersonName(person.getName());
            attribution.setHandle(person.getHandle());
        }
        if (!attributions.isEmpty()) {
            Proposals.attach(session, attributions,
                             (Attribution) attributions.get(0));
            Claims.attach(session, attributions, workNo);
            Objections.attach(session, attributions, workNo);
        }
        return attributions;
    }

    /** The attribution at a place as it was typed; null if none. */
    static Attribution at(List attributions, String place) {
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
            personNo = ofHandle(session, handle, objections);
        } else if (CLAIMANT.equals(who)) {
            if (attribution.getClaim() == null) {
                objections.put("who",
                               "Nobody has said this author is them.");
            } else {
                personNo = new Integer(attribution.getClaim().getPersonNo());
            }
        } else if (NEW.equals(who)) {
            nameObjections(name, objections);
        } else if (NOBODY.equals(who)) {
            // To say nobody where nobody stands is how a claim is
            // declined (IDENT-2, 4.3), and is nothing otherwise.
            if (attribution.getPersonNo() == null
                    && attribution.getClaim() == null) {
                objections.put("who", "This author is identified with"
                                      + " nobody as it is.");
            }
        } else {
            objections.put("who", "Please say who this author is.");
        }
        if (personNo != null) {
            for (int i = 0; i < attributions.size(); i++) {
                Attribution other = (Attribution) attributions.get(i);
                if (!other.isOf(personNo.intValue())) {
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

    /**
     * The person of a handle as it was typed; null, with the
     * objection put under "handle", if there is none.
     */
    static Integer ofHandle(DatabaseSession session, String handle,
                            Map objections) {
        String typed = handle == null ? "" : handle.trim();
        PersonRecord person = byHandle(session, typed);
        if (typed.length() == 0) {
            objections.put("handle", "Please give the handle of the person.");
        } else if (person == null) {
            objections.put("handle", "No person here has that handle.");
        } else {
            return new Integer(person.getPersonNo());
        }
        return null;
    }

    /** Puts under "name" what is wrong with the name of a new person. */
    static void nameObjections(String name, Map objections) {
        int length = name == null ? 0 : name.trim().length();
        if (length == 0) {
            objections.put("name", "Please write the person's name.");
        } else if (length > LONGEST_NAME) {
            objections.put("name", "That is too long for us: "
                    + LONGEST_NAME + " characters is the most.");
        }
    }

    /**
     * The one person a record or a person is, by the earliest
     * handle that leads to them; null if none does.
     */
    static PersonRecord byNumber(DatabaseSession session, int personNo) {
        return Records.canonical(session, personNo);
    }

    /** The one person a handle leads to; null if it was never given. */
    static PersonRecord byHandle(DatabaseSession session,
                                 String handle) {
        PersonRecord record = Records.raw(session, handle);
        return record == null ? null
                : Records.canonical(session, record.getPersonNo());
    }

    /** The record of a person, who is given a handle if they lack one. */
    private PersonRecord withHandle(DatabaseSession session, int personNo) {
        PersonRecord person = Records.canonical(session, personNo);
        if (person == null) {
            PersonRecord asked = new PersonRecord();
            asked.setPersonNo(personNo);
            PersonRecord next = (PersonRecord) session.queryOne(
                    "personHandle.nextNumber", null, PersonRecord.class);
            asked.setHandle(prefix + "/" + digits(next.getNumber()));
            session.update("personHandle.insert", asked);
            person = Records.canonical(session, personNo);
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
