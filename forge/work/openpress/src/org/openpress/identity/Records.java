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
 * being, and the claim that a record made without its person is
 * the holder of an account (note doc/identity-2.txt, IDENT-2, 6).
 * Every method works within a transaction of the caller's;
 * Identities is the way in.
 */
final class Records {

    private Records() {
    }

    /** The person a record has been stated to be, or itself. */
    static int resolved(DatabaseSession session, int personNo) {
        RecordClaim asked = new RecordClaim();
        asked.setRecordNo(personNo);
        RecordClaim same = (RecordClaim) session.queryOne(
                "samePerson.ofRecord", asked, RecordClaim.class);
        return same == null ? personNo : same.getPersonNo();
    }

    /**
     * The one person a record or a person is, by the earliest of
     * the handles that lead to them; null if none does (6.3).
     */
    static PersonRecord canonical(DatabaseSession session, int personNo) {
        PersonRecord asked = new PersonRecord();
        asked.setPersonNo(resolved(session, personNo));
        List handles = session.query("personRecord.handles", asked,
                                     PersonRecord.class);
        if (handles.isEmpty()) {
            return null;
        }
        PersonRecord first = (PersonRecord) handles.get(0);
        asked.setHandle(first.getHandle());
        asked.setGivenAt(first.getGivenAt());
        asked.setName(name(session, asked.getPersonNo()));
        List others = new ArrayList();
        for (int i = 1; i < handles.size(); i++) {
            others.add(((PersonRecord) handles.get(i)).getHandle());
        }
        asked.setOtherHandles(others);
        return asked;
    }

    /** The record a handle was given to, whoever it is; null if none. */
    static PersonRecord raw(DatabaseSession session, String handle) {
        PersonRecord asked = new PersonRecord();
        asked.setHandle(handle);
        return (PersonRecord) session.queryOne("personRecord.byHandle",
                                               asked, PersonRecord.class);
    }

    static boolean isUnclaimed(DatabaseSession session,
                               PersonRecord record) {
        return session.queryOne("identification.account", record,
                                Account.class) == null
               && resolved(session, record.getPersonNo())
                  == record.getPersonNo();
    }

    static RecordClaim waiting(DatabaseSession session,
                               PersonRecord record) {
        RecordClaim asked = new RecordClaim();
        asked.setRecordNo(record.getPersonNo());
        return (RecordClaim) session.queryOne("recordClaim.waiting", asked,
                                              RecordClaim.class);
    }

    /** Whether a record and a person are two authors of one article. */
    private static boolean together(DatabaseSession session, int recordNo,
                                    int personNo) {
        RecordClaim asked = new RecordClaim();
        asked.setRecordNo(recordNo);
        asked.setPersonNo(personNo);
        return !session.query("samePerson.together", asked,
                              RecordClaim.class).isEmpty();
    }

    /** Why not, in words for the claimant; null if they may (6.1). */
    static String objection(DatabaseSession session, Account account,
                            PersonRecord record) {
        if (session.queryOne("identification.account", record,
                             Account.class) != null) {
            return "This is the record of somebody who has an account of"
                   + " their own.";
        }
        if (resolved(session, record.getPersonNo())
                != record.getPersonNo()) {
            return "This record is joined to a person already.";
        }
        if (together(session, record.getPersonNo(),
                     account.getPersonNo())) {
            return "You and this record are both authors of one article.";
        }
        RecordClaim waiting = waiting(session, record);
        if (waiting != null) {
            return waiting.getPersonNo() == account.getPersonNo()
                    ? "You have said so already; the editors have yet to"
                      + " answer."
                    : "Somebody has said this record is them; the editors"
                      + " have yet to answer.";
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
     * The editors of the works in which a record stands identified,
     * each an Editor, once each (6.2).
     */
    static List editors(DatabaseSession session, PersonRecord record) {
        List editors = new ArrayList();
        List seen = new ArrayList();
        List articles = session.query("identification.articles", record,
                                      Article.class);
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

    static boolean mayAnswer(DatabaseSession session, Account account,
                             PersonRecord record) {
        RecordClaim waiting = waiting(session, record);
        if (account == null || waiting == null
                || waiting.getPersonNo() == account.getPersonNo()) {
            return false;
        }
        List editors = editors(session, record);
        for (int i = 0; i < editors.size(); i++) {
            if (((Editor) editors.get(i)).getPersonNo()
                    == account.getPersonNo()) {
                return true;
            }
        }
        return false;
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
        List editors = editors(session, record);
        for (int i = 0; i < editors.size(); i++) {
            Editor editor = (Editor) editors.get(i);
            Map letter = new HashMap();
            letter.put("message", "record-claimed");
            letter.put("to", editor.getAddress());
            letter.put("name", editor.getName());
            letter.put("claimant", claimant);
            letter.put("record", record.getName());
            letter.put("person", record.getHandle());
            queue(session, mail, letter);
        }
        return made;
    }

    /** Why the claim that waits cannot be confirmed; null if it can. */
    static String confirmationObjection(DatabaseSession session,
                                        PersonRecord record) {
        RecordClaim waiting = waiting(session, record);
        return waiting != null && together(session, record.getPersonNo(),
                                           waiting.getPersonNo())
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
        if (confirm) {
            session.update("samePerson.insert", claim);
        }
        Account theirs = (Account) session.queryOne(
                "identification.account", claim, Account.class);
        if (theirs != null) {
            Map letter = new HashMap();
            letter.put("message", "record-claim-answered");
            letter.put("to", theirs.getAddress());
            letter.put("name", claim.getPersonName());
            letter.put("outcome", claim.getOutcome());
            letter.put("record", record.getName());
            if (confirm) {
                letter.put("person", canonical(session,
                        record.getPersonNo()).getHandle());
            }
            queue(session, mail, letter);
        }
        return claim;
    }

    private static String name(DatabaseSession session, int personNo) {
        Person asked = new Person();
        asked.setPersonNo(personNo);
        return ((Person) session.queryOne("person.byNumber", asked,
                                          Person.class)).getName();
    }

    private static void queue(DatabaseSession session, JobQueue mail,
                              Map letter) {
        Job job = new Job();
        job.writeBody(letter);
        mail.put(session, job);
    }
}
