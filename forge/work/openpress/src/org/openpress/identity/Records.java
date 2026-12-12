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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.iterator.queue.Job;
import com.iterator.queue.JobQueue;
import com.iterator.sql.DatabaseSession;

import org.openpress.account.Account;
import org.openpress.account.Person;
import org.openpress.journal.Article;
import org.openpress.journal.Editor;
import org.openpress.journal.Journals;
import org.openpress.journal.Submission;
import org.openpress.journal.Submissions;

/**
 * The records of persons, which may be more than one of a human
 * being: the statements that two are one person, and the claim
 * that a record is the holder of an account (notes
 * doc/identity-2.txt, IDENT-2, 6, and doc/identity-3.txt, IDENT-3).
 * Every method works within a transaction of the caller's;
 * Identities is the way in.
 */
final class Records {

    /** The grounds of a statement of sameness (IDENT-3, 3.2). */
    static final String CLAIM = "claim";
    static final String HOLDER = "holder";
    static final String EDITOR = "editor";
    static final String PRESS = "press";

    private static final Comparator BY_NUMBER = new Comparator() {
        public int compare(Object one, Object other) {
            return ((Sameness) one).getStatementNo()
                   - ((Sameness) other).getStatementNo();
        }
    };

    /** Records with a handle before those without, the earliest first. */
    private static final Comparator EARLIEST = new Comparator() {
        public int compare(Object one, Object other) {
            PersonRecord a = (PersonRecord) one;
            PersonRecord b = (PersonRecord) other;
            if (a.getHandle() == null || b.getHandle() == null) {
                return a.getHandle() != null ? -1
                        : b.getHandle() != null ? 1
                        : a.getPersonNo() - b.getPersonNo();
            }
            int order = Records.order(a.getGivenAt(), b.getGivenAt());
            return order != 0 ? order
                    : a.getHandle().compareTo(b.getHandle());
        }
    };

    /** The latest published first. */
    private static final Comparator LATEST = new Comparator() {
        public int compare(Object one, Object other) {
            Article a = (Article) one;
            Article b = (Article) other;
            int order = Records.order(b.getPublishedAt(),
                                      a.getPublishedAt());
            return order != 0 ? order : b.getWorkNo() - a.getWorkNo();
        }
    };

    private Records() {
    }

    /** Less than nothing when the first time is the earlier. */
    private static int order(java.sql.Timestamp a, java.sql.Timestamp b) {
        // On this Java the seconds are in the one and their fraction
        // in the other (note SQL-4 of iterator-sql).
        long seconds = a.getTime() / 1000 - b.getTime() / 1000;
        return seconds < 0 ? -1 : seconds > 0 ? 1
                : a.getNanos() - b.getNanos();
    }

    /**
     * The numbers of the records that are one person with a record,
     * each an Integer, itself the first (IDENT-3, 3.3).
     */
    static List members(DatabaseSession session, int personNo) {
        return members(session, personNo, 0);
    }

    /**
     * As members(), were one statement not to stand.
     *
     * @param without the number of that statement; 0 for none
     */
    static List members(DatabaseSession session, int personNo,
                        int without) {
        List members = new ArrayList();
        members.add(new Integer(personNo));
        for (int i = 0; i < members.size(); i++) {
            Sameness asked = new Sameness();
            asked.setOneNo(((Integer) members.get(i)).intValue());
            List standing = session.query("sameness.standing", asked,
                                          Sameness.class);
            for (int j = 0; j < standing.size(); j++) {
                Sameness same = (Sameness) standing.get(j);
                if (same.getStatementNo() == without) {
                    continue;
                }
                Integer one = new Integer(same.getOneNo());
                Integer other = new Integer(same.getOtherNo());
                if (!members.contains(one)) {
                    members.add(one);
                }
                if (!members.contains(other)) {
                    members.add(other);
                }
            }
        }
        return members;
    }

    /** The record of each of some numbers, its handle null if none. */
    private static List records(DatabaseSession session, List members) {
        List records = new ArrayList();
        for (int i = 0; i < members.size(); i++) {
            PersonRecord asked = new PersonRecord();
            asked.setPersonNo(((Integer) members.get(i)).intValue());
            PersonRecord record = (PersonRecord) session.queryOne(
                    "personRecord.byNumber", asked, PersonRecord.class);
            if (record == null) {
                record = asked;
                record.setName(name(session, asked.getPersonNo()));
            }
            records.add(record);
        }
        Collections.sort(records, EARLIEST);
        return records;
    }

    /** Those of some records that have an account, in their order. */
    private static List holders(DatabaseSession session, List records) {
        List holders = new ArrayList();
        for (int i = 0; i < records.size(); i++) {
            if (session.queryOne("identification.account", records.get(i),
                                 Account.class) != null) {
                holders.add(records.get(i));
            }
        }
        return holders;
    }

    /**
     * The one person a record is: under the name of the record that
     * heads and by the earliest of the handles that lead to them
     * (IDENT-3, 3.4, 3.5); null if no handle does.
     */
    static PersonRecord canonical(DatabaseSession session, int personNo) {
        List members = members(session, personNo);
        List records = records(session, members);
        PersonRecord first = (PersonRecord) records.get(0);
        if (first.getHandle() == null) {
            return null;
        }
        PersonRecord head = first;
        if (records.size() > 1) {
            List holders = holders(session, records);
            if (!holders.isEmpty()) {
                head = (PersonRecord) holders.get(0);
            }
        }
        PersonRecord one = new PersonRecord();
        one.setPersonNo(head.getPersonNo());
        one.setName(head.getName());
        one.setHandle(first.getHandle());
        one.setGivenAt(first.getGivenAt());
        one.setMembers(members);
        List handles = new ArrayList();
        List names = new ArrayList();
        for (int i = 0; i < records.size(); i++) {
            PersonRecord record = (PersonRecord) records.get(i);
            if (i > 0 && record.getHandle() != null) {
                handles.add(record.getHandle());
            }
            if (!record.getName().equals(head.getName())
                    && !names.contains(record.getName())) {
                names.add(record.getName());
            }
        }
        one.setOtherHandles(handles);
        one.setOtherNames(names);
        return one;
    }

    /** The record a handle was given to, whoever it is; null if none. */
    static PersonRecord raw(DatabaseSession session, String handle) {
        PersonRecord asked = new PersonRecord();
        asked.setHandle(handle);
        return (PersonRecord) session.queryOne("personRecord.byHandle",
                                               asked, PersonRecord.class);
    }

    /**
     * The published works in which any of some records stands
     * identified, each an Article with its number, the latest
     * published first.
     */
    static List articles(DatabaseSession session, List members) {
        List articles = new ArrayList();
        List seen = new ArrayList();
        for (int i = 0; i < members.size(); i++) {
            PersonRecord asked = new PersonRecord();
            asked.setPersonNo(((Integer) members.get(i)).intValue());
            List found = session.query("identification.articles", asked,
                                       Article.class);
            for (int j = 0; j < found.size(); j++) {
                Article article = (Article) found.get(j);
                Integer workNo = new Integer(article.getWorkNo());
                if (!seen.contains(workNo)) {
                    seen.add(workNo);
                    articles.add(article);
                }
            }
        }
        Collections.sort(articles, LATEST);
        return articles;
    }

    /**
     * Whether a record that is one person with some stands, in any
     * article, beside a record that is one with others: they are
     * then two authors of it (IDENT-3, 3.7).
     */
    static boolean together(DatabaseSession session, List some,
                            List others) {
        for (int i = 0; i < some.size(); i++) {
            for (int j = 0; j < others.size(); j++) {
                Sameness asked = new Sameness();
                asked.setOneNo(((Integer) some.get(i)).intValue());
                asked.setOtherNo(((Integer) others.get(j)).intValue());
                if (!session.query("sameness.together", asked,
                                   Article.class).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The accounts of those of some records that have one. */
    static List accounts(DatabaseSession session, List members) {
        List accounts = new ArrayList();
        for (int i = 0; i < members.size(); i++) {
            PersonRecord asked = new PersonRecord();
            asked.setPersonNo(((Integer) members.get(i)).intValue());
            Account account = (Account) session.queryOne(
                    "identification.account", asked, Account.class);
            if (account != null) {
                accounts.add(account);
            }
        }
        return accounts;
    }

    static boolean isUnclaimed(DatabaseSession session,
                               PersonRecord record) {
        return accounts(session, members(session,
                                         record.getPersonNo())).isEmpty();
    }

    /**
     * The statements that stand among some records, each a Sameness
     * with the names and handles of its two records, the earliest
     * first (IDENT-3, 8.1).
     */
    static List standing(DatabaseSession session, List members) {
        List statements = new ArrayList();
        List seen = new ArrayList();
        for (int i = 0; i < members.size(); i++) {
            Sameness asked = new Sameness();
            asked.setOneNo(((Integer) members.get(i)).intValue());
            List found = session.query("sameness.standing", asked,
                                       Sameness.class);
            for (int j = 0; j < found.size(); j++) {
                Sameness same = (Sameness) found.get(j);
                Integer number = new Integer(same.getStatementNo());
                if (!seen.contains(number)) {
                    seen.add(number);
                    statements.add(shown(session, same));
                }
            }
        }
        Collections.sort(statements, BY_NUMBER);
        return statements;
    }

    /** A statement by its number, as shown; null unless it stands. */
    static Sameness standing(DatabaseSession session, int statementNo) {
        Sameness asked = new Sameness();
        asked.setStatementNo(statementNo);
        Sameness same = (Sameness) session.queryOne("sameness.numbered",
                                                    asked, Sameness.class);
        return same == null ? null : shown(session, same);
    }

    private static Sameness shown(DatabaseSession session, Sameness same) {
        List one = new ArrayList();
        one.add(new Integer(same.getOneNo()));
        PersonRecord record = (PersonRecord) records(session, one).get(0);
        same.setOneName(record.getName());
        same.setOneHandle(record.getHandle());
        List other = new ArrayList();
        other.add(new Integer(same.getOtherNo()));
        record = (PersonRecord) records(session, other).get(0);
        same.setOtherName(record.getName());
        same.setOtherHandle(record.getHandle());
        if (same.getMadeBy() != null) {
            same.setMadeByName(name(session, same.getMadeBy().intValue()));
        }
        return same;
    }

    /** Whether somebody is shown what is stated of a record (8.2). */
    static boolean maySee(DatabaseSession session, Account account,
                          PersonRecord record) {
        if (account == null || record == null) {
            return false;
        }
        List members = members(session, record.getPersonNo());
        return members.contains(new Integer(account.getPersonNo()))
               || edits(session, account, members);
    }

    /** Whether an editor may join a record to any other (4.1). */
    static boolean mayJoin(DatabaseSession session, Account account,
                           PersonRecord record) {
        if (account == null || record == null) {
            return false;
        }
        List members = members(session, record.getPersonNo());
        return accounts(session, members).isEmpty()
               && edits(session, account, members);
    }

    /** Why not that one, in words for the editor; null if they may. */
    static String joinObjection(DatabaseSession session, Account editor,
                                PersonRecord record, String handle) {
        String typed = handle == null ? "" : handle.trim();
        if (typed.length() == 0) {
            return "Please give the handle of the other record.";
        }
        PersonRecord other = raw(session, typed);
        if (other == null) {
            return "No person here has that handle.";
        }
        List members = members(session, record.getPersonNo());
        if (members.contains(new Integer(other.getPersonNo()))) {
            return "They are one person already.";
        }
        List others = members(session, other.getPersonNo());
        if (!accounts(session, others).isEmpty()) {
            return "That is the record of somebody who has an account;"
                   + " only they can say that it is also this person.";
        }
        if (!edits(session, editor, others)) {
            return "You edit nothing that record is identified with;"
                   + " please write to the press.";
        }
        if (together(session, members, others)) {
            return "They are both authors of one article.";
        }
        return null;
    }

    /** Whether somebody may take a statement back (7.2). */
    static boolean mayPart(DatabaseSession session, Account account,
                           Sameness same) {
        if (account == null || same == null) {
            return false;
        }
        // The two parts they would fall into without it.
        List one = members(session, same.getOneNo(),
                           same.getStatementNo());
        List other = members(session, same.getOtherNo(),
                             same.getStatementNo());
        Integer reader = new Integer(account.getPersonNo());
        if (EDITOR.equals(same.getGround())) {
            return edits(session, account, one)
                   && edits(session, account, other);
        }
        if (CLAIM.equals(same.getGround())) {
            // The first is the record that was claimed.
            return !other.contains(reader) && edits(session, account, one);
        }
        if (HOLDER.equals(same.getGround())) {
            return one.contains(reader) || other.contains(reader);
        }
        return false;
    }

    /**
     * Stores the statement that the two records of a statement are
     * two people, and tells the holders of accounts among them (7).
     *
     * @param by who states it; null for the press
     */
    static Sameness part(DatabaseSession session, JobQueue mail,
                         Account by, Sameness same) {
        List were = members(session, same.getOneNo());
        Sameness parted = new Sameness();
        parted.setStatementNo(same.getStatementNo());
        parted.setMadeBy(by == null ? null
                : new Integer(by.getPersonNo()));
        session.update("difference.insert", parted);
        tell(session, mail, "records-parted", were, same, by);
        return same;
    }

    /** For the press: refused with words for the shell (6.1). */
    static Sameness joinForPress(DatabaseSession session, JobQueue mail,
                                 String handle, String other) {
        PersonRecord one = named(session, handle);
        PersonRecord two = named(session, other);
        String both = one.getHandle() + " and " + two.getHandle();
        List members = members(session, one.getPersonNo());
        if (members.contains(new Integer(two.getPersonNo()))) {
            throw new IllegalArgumentException(both
                    + " are one person already");
        }
        if (together(session, members,
                     members(session, two.getPersonNo()))) {
            throw new IllegalArgumentException(both
                    + " are both authors of one article");
        }
        Sameness same = shown(session, state(session, one.getPersonNo(),
                two.getPersonNo(), PRESS, null, null));
        tell(session, mail, "records-joined",
             members(session, one.getPersonNo()), same, null);
        return same;
    }

    /** For the press: refused with words for the shell (6.2). */
    static void partForPress(DatabaseSession session, JobQueue mail,
                             String handle, String other) {
        PersonRecord one = named(session, handle);
        PersonRecord two = named(session, other);
        List single = new ArrayList();
        single.add(new Integer(one.getPersonNo()));
        List standing = standing(session, single);
        boolean parted = false;
        for (int i = 0; i < standing.size(); i++) {
            Sameness same = (Sameness) standing.get(i);
            if (same.getOneNo() == two.getPersonNo()
                    || same.getOtherNo() == two.getPersonNo()) {
                part(session, mail, null, same);
                parted = true;
            }
        }
        if (!parted) {
            throw new IllegalArgumentException("no statement that stands"
                    + " says that " + one.getHandle() + " and "
                    + two.getHandle() + " are one person");
        }
    }

    private static PersonRecord named(DatabaseSession session,
                                      String handle) {
        String typed = handle == null ? "" : handle.trim();
        PersonRecord record = raw(session, typed);
        if (record == null) {
            throw new IllegalArgumentException("no person has the handle "
                                               + typed);
        }
        return record;
    }

    /**
     * Tells each holder of an account among some records what has
     * been stated of two of them, but not the one who stated it
     * (6.3, 7.3).
     */
    private static void tell(DatabaseSession session, JobQueue mail,
                             String message, List members, Sameness same,
                             Account by) {
        List accounts = accounts(session, members);
        for (int i = 0; i < accounts.size(); i++) {
            Account theirs = (Account) accounts.get(i);
            if (by != null && by.getPersonNo() == theirs.getPersonNo()) {
                continue;
            }
            Map letter = new HashMap();
            letter.put("message", message);
            letter.put("to", theirs.getAddress());
            letter.put("name", name(session, theirs.getPersonNo()));
            letter.put("first", same.getOneName());
            letter.put("second", same.getOtherName());
            // Where their own page now is, if they have one.
            PersonRecord page = canonical(session, theirs.getPersonNo());
            if (page != null) {
                letter.put("person", page.getHandle());
            }
            queue(session, mail, letter);
        }
    }

    static RecordClaim waiting(DatabaseSession session,
                               PersonRecord record) {
        RecordClaim asked = new RecordClaim();
        asked.setRecordNo(record.getPersonNo());
        return (RecordClaim) session.queryOne("recordClaim.waiting", asked,
                                              RecordClaim.class);
    }

    /**
     * Why not, in words for the claimant; null if they may (IDENT-2,
     * 6.1; IDENT-3, 5.1).
     */
    static String objection(DatabaseSession session, Account account,
                            PersonRecord record) {
        List members = members(session, record.getPersonNo());
        if (members.contains(new Integer(account.getPersonNo()))) {
            return "This record is yours already.";
        }
        if (together(session, members,
                     members(session, account.getPersonNo()))) {
            return "You and this record are both authors of one article.";
        }
        RecordClaim waiting = waiting(session, record);
        if (waiting != null) {
            // Who is waited for (IDENT-3, 5.2).
            String who = accounts(session, members).isEmpty()
                    ? "the editors have" : "its holder has";
            return waiting.getPersonNo() == account.getPersonNo()
                    ? "You have said so already; " + who + " yet to"
                      + " answer."
                    : "Somebody has said this record is them; " + who
                      + " yet to answer.";
        }
        RecordClaim asked = new RecordClaim();
        asked.setRecordNo(record.getPersonNo());
        asked.setPersonNo(account.getPersonNo());
        if (!session.query("recordClaim.declined", asked,
                           RecordClaim.class).isEmpty()) {
            return "The editors have declined this before; please write"
                   + " to them.";
        }
        return null;
    }

    /**
     * The editors of the works in which any of some records stands
     * identified, each an Editor, once each (6.2).
     */
    static List editors(DatabaseSession session, List members) {
        List editors = new ArrayList();
        List seen = new ArrayList();
        List articles = articles(session, members);
        for (int i = 0; i < articles.size(); i++) {
            Submission submission = Submissions.ofWork(session,
                    ((Article) articles.get(i)).getWorkNo());
            List ofJournal = Journals.editors(session,
                                              submission.getJournalNo());
            for (int j = 0; j < ofJournal.size(); j++) {
                Editor editor = (Editor) ofJournal.get(j);
                Integer personNo = new Integer(editor.getPersonNo());
                // The editors of a work are not its submitter.
                if (editor.getPersonNo() == submission.getPersonNo()
                        || seen.contains(personNo)) {
                    continue;
                }
                seen.add(personNo);
                editors.add(editor);
            }
        }
        return editors;
    }

    /** Whether somebody is among the editors of works of some records. */
    static boolean edits(DatabaseSession session, Account account,
                         List members) {
        List editors = editors(session, members);
        for (int i = 0; i < editors.size(); i++) {
            if (((Editor) editors.get(i)).getPersonNo()
                    == account.getPersonNo()) {
                return true;
            }
        }
        return false;
    }

    static boolean mayAnswer(DatabaseSession session, Account account,
                             PersonRecord record) {
        RecordClaim waiting = waiting(session, record);
        if (account == null || waiting == null) {
            return false;
        }
        Integer reader = new Integer(account.getPersonNo());
        if (members(session, waiting.getPersonNo()).contains(reader)) {
            return false;
        }
        // A record with an account is answered for by its holder
        // and by nobody else (IDENT-3, 5.2).
        List members = members(session, record.getPersonNo());
        if (!accounts(session, members).isEmpty()) {
            return members.contains(reader);
        }
        return edits(session, account, members);
    }

    /** Stores a claim found in order and tells the editors (6.2). */
    static RecordClaim claim(DatabaseSession session, JobQueue mail,
                             Account account, PersonRecord record) {
        RecordClaim made = (RecordClaim) session.queryOne(
                "recordClaim.nextNumber", null, RecordClaim.class);
        made.setRecordNo(record.getPersonNo());
        made.setPersonNo(account.getPersonNo());
        session.update("recordClaim.insert", made);
        String claimant = name(session, account.getPersonNo());
        List members = members(session, record.getPersonNo());
        List holders = accounts(session, members);
        // Whoever will answer is told: the holder of the record, or
        // failing one the editors (IDENT-3, 5.3).
        for (int i = 0; i < holders.size(); i++) {
            Account holder = (Account) holders.get(i);
            Map letter = new HashMap();
            letter.put("message", "record-claimed");
            letter.put("to", holder.getAddress());
            letter.put("name", name(session, holder.getPersonNo()));
            letter.put("claimant", claimant);
            letter.put("record", record.getName());
            letter.put("person", record.getHandle());
            letter.put("yours", "yes");
            queue(session, mail, letter);
        }
        List editors = holders.isEmpty() ? editors(session, members)
                                         : new ArrayList();
        for (int i = 0; i < editors.size(); i++) {
            Editor editor = (Editor) editors.get(i);
            Map letter = new HashMap();
            letter.put("message", "record-claimed");
            letter.put("to", editor.getAddress());
            letter.put("name", editor.getName());
            letter.put("claimant", claimant);
            letter.put("record", record.getName());
            letter.put("person", record.getHandle());
            letter.put("yours", "no");
            queue(session, mail, letter);
        }
        return made;
    }

    /** Why the claim that waits cannot be confirmed; null if it can. */
    static String confirmationObjection(DatabaseSession session,
                                        PersonRecord record) {
        RecordClaim waiting = waiting(session, record);
        return waiting != null && together(session,
                members(session, record.getPersonNo()),
                members(session, waiting.getPersonNo()))
                ? "The claimant and this record are both authors of one"
                  + " article."
                : null;
    }

    /** Records the answer to the claim that waits, and tells them. */
    static RecordClaim answer(DatabaseSession session, JobQueue mail,
                              Account editor, PersonRecord record,
                              boolean confirm) {
        RecordClaim claim = waiting(session, record);
        claim.setOutcome(confirm ? Claims.CONFIRMED : Claims.DECLINED);
        claim.setAnsweredBy(editor.getPersonNo());
        session.update("recordClaimOutcome.insert", claim);
        // Who answered, which is also the ground: the holder of the
        // record, or an editor for a record that has none (IDENT-3,
        // 3.2, 5.2).  Asked before the two are joined.
        boolean held = !accounts(session, members(session,
                claim.getRecordNo())).isEmpty();
        if (confirm) {
            state(session, claim.getRecordNo(), claim.getPersonNo(),
                  held ? HOLDER : CLAIM, new Integer(claim.getClaimNo()),
                  new Integer(editor.getPersonNo()));
        }
        Account theirs = (Account) session.queryOne(
                "identification.account", claim, Account.class);
        if (theirs != null) {
            Map letter = new HashMap();
            letter.put("message", "record-claim-answered");
            letter.put("to", theirs.getAddress());
            letter.put("name", claim.getPersonName());
            letter.put("outcome", claim.getOutcome());
            letter.put("by", held ? "holder" : "editors");
            letter.put("record", record.getName());
            if (confirm) {
                letter.put("person", canonical(session,
                        record.getPersonNo()).getHandle());
            }
            queue(session, mail, letter);
        }
        return claim;
    }

    /** Stores the statement that two records are one person (3.1). */
    static Sameness state(DatabaseSession session, int oneNo, int otherNo,
                          String ground, Integer claimNo, Integer madeBy) {
        Sameness same = (Sameness) session.queryOne("sameness.nextNumber",
                                                    null, Sameness.class);
        same.setOneNo(oneNo);
        same.setOtherNo(otherNo);
        same.setGround(ground);
        same.setClaimNo(claimNo);
        same.setMadeBy(madeBy);
        session.update("sameness.insert", same);
        return same;
    }

    static String name(DatabaseSession session, int personNo) {
        Person asked = new Person();
        asked.setPersonNo(personNo);
        return ((Person) session.queryOne("person.byNumber", asked,
                                          Person.class)).getName();
    }

    static void queue(DatabaseSession session, JobQueue mail, Map letter) {
        Job job = new Job();
        job.writeBody(letter);
        mail.put(session, job);
    }
}
