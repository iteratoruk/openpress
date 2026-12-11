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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.iterator.commons.StringUtil;
import com.iterator.queue.Job;
import com.iterator.queue.JobQueue;
import com.iterator.sql.DatabaseSession;

import org.openpress.account.Account;
import org.openpress.journal.Editor;
import org.openpress.journal.Journals;
import org.openpress.journal.Submission;
import org.openpress.journal.Submissions;
import org.openpress.work.Work;

/**
 * The objection of a person that an identification of them is
 * wrong (note doc/identity-2.txt, IDENT-2, 5).  Every method works
 * within a transaction of the caller's; Identities is the way in.
 */
final class Objections {

    static final String SET_ASIDE = "set aside";
    static final String UPHELD = "upheld";

    /** The most characters of the words and of the reason. */
    private static final int LONGEST = 1000;

    private static final String TOO_LONG =
        "That is too long for us: 1,000 characters is the most.";

    private Objections() {
    }

    /**
     * Puts on each attribution of a work the objection to what
     * stands there that no editor has answered.
     */
    static void attach(DatabaseSession session, List attributions,
                       int workNo) {
        Attribution asked = new Attribution();
        asked.setWorkNo(workNo);
        List open = session.query("objection.open", asked, Objection.class);
        for (int i = 0; i < open.size(); i++) {
            Objection objection = (Objection) open.get(i);
            for (int j = 0; j < attributions.size(); j++) {
                Attribution attribution = (Attribution) attributions.get(j);
                if (attribution.getIdentificationNo()
                        == objection.getIdentificationNo()) {
                    attribution.setObjection(objection);
                }
            }
        }
    }

    /**
     * The objection to an identification, with its answer if it has
     * one; null if nobody objected.
     */
    static Objection of(DatabaseSession session, int identificationNo) {
        Objection asked = new Objection();
        asked.setIdentificationNo(identificationNo);
        Objection made = (Objection) session.queryOne(
                "objection.ofIdentification", asked, Objection.class);
        if (made == null) {
            return null;
        }
        Objection answer = (Objection) session.queryOne(
                "objectionOutcome.ofObjection", made, Objection.class);
        if (answer != null) {
            made.setOutcome(answer.getOutcome());
            made.setReason(answer.getReason());
            made.setAnsweredBy(answer.getAnsweredBy());
        }
        return made;
    }

    /** Why not, in words for the person; null if they may (5.1). */
    static String mayNot(DatabaseSession session, Account account,
                         Work work, String place) {
        Attribution attribution = Identities.at(Identities.attributions(
                session, work.getWorkNo()), place);
        if (attribution == null) {
            return "This article has no author at that place.";
        }
        if (attribution.getPersonNo() == null || attribution.getPersonNo()
                .intValue() != account.getPersonNo()) {
            return "You are not identified with this author.";
        }
        Objection made = of(session, attribution.getIdentificationNo());
        if (made == null) {
            return null;
        }
        return made.getOutcome() == null
                ? "You have said so already; the editors have yet to answer."
                : "The editors have upheld this; please write to them.";
    }

    static Map wordsObjections(String words) {
        Map objections = new HashMap();
        if (words != null && words.trim().length() > LONGEST) {
            objections.put("words", TOO_LONG);
        }
        return objections;
    }

    /** Stores an objection found in order and tells the editors. */
    static Objection object(DatabaseSession session, JobQueue mail,
                            Account account, Work work, String place,
                            String words) {
        Attribution attribution = Identities.at(Identities.attributions(
                session, work.getWorkNo()), place);
        Objection made = (Objection) session.queryOne(
                "objection.nextNumber", null, Objection.class);
        made.setIdentificationNo(attribution.getIdentificationNo());
        made.setPersonNo(account.getPersonNo());
        made.setWords(words == null || words.trim().length() == 0
                ? null : words.trim());
        session.update("objection.insert", made);
        Submission submission = Submissions.ofWork(session,
                                                   work.getWorkNo());
        List editors = Journals.editors(session, submission.getJournalNo());
        for (int i = 0; i < editors.size(); i++) {
            Editor editor = (Editor) editors.get(i);
            if (editor.getPersonNo() == submission.getPersonNo()) {
                continue;
            }
            // What the person wrote is read where the editors
            // answer, and is not sent about.
            Map letter = about("identification-objected", submission,
                               attribution);
            letter.put("to", editor.getAddress());
            letter.put("name", editor.getName());
            letter.put("person", attribution.getPersonName());
            queue(session, mail, letter);
        }
        return made;
    }

    static Map upholdObjections(DatabaseSession session, Work work,
                                String place, String reason) {
        Map objections = new HashMap();
        Attribution attribution = Identities.at(Identities.attributions(
                session, work.getWorkNo()), place);
        if (attribution == null) {
            objections.put("place",
                           "This article has no author at that place.");
            return objections;
        }
        if (attribution.getObjection() == null) {
            objections.put("who",
                           "Nobody has objected to this identification.");
        }
        int length = reason == null ? 0 : reason.trim().length();
        if (length == 0) {
            objections.put("reason", "Please give the reason, which the"
                                     + " person is told.");
        } else if (length > LONGEST) {
            objections.put("reason", TOO_LONG);
        }
        return objections;
    }

    /**
     * Records how an editor answered the objection that waits on an
     * attribution, and tells the person (5.3, 5.4).
     */
    static Objection answer(DatabaseSession session, JobQueue mail,
                            Attribution attribution, String outcome,
                            String reason, Account editor,
                            Submission submission) {
        Objection open = attribution.getObjection();
        open.setOutcome(outcome);
        open.setReason(reason);
        open.setAnsweredBy(editor.getPersonNo());
        session.update("objectionOutcome.insert", open);
        Account theirs = (Account) session.queryOne(
                "identification.account", open, Account.class);
        if (theirs != null) {
            Map letter = about("objection-answered", submission,
                               attribution);
            letter.put("to", theirs.getAddress());
            letter.put("name", attribution.getPersonName());
            letter.put("outcome", outcome);
            if (reason != null) {
                letter.put("reason", StringUtil.fold(reason, 72));
            }
            queue(session, mail, letter);
        }
        return open;
    }

    private static Map about(String message, Submission submission,
                             Attribution attribution) {
        Map letter = new HashMap();
        letter.put("message", message);
        letter.put("written", attribution.getName());
        letter.put("place", String.valueOf(attribution.getPlace()));
        letter.put("title", submission.getTitle());
        letter.put("journal", submission.getJournalTitle());
        letter.put("handle", submission.getHandle());
        return letter;
    }

    private static void queue(DatabaseSession session, JobQueue mail,
                              Map letter) {
        Job job = new Job();
        job.writeBody(letter);
        mail.put(session, job);
    }
}
