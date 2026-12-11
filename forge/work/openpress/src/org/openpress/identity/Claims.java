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

import com.iterator.queue.Job;
import com.iterator.queue.JobQueue;
import com.iterator.sql.DatabaseSession;

import org.openpress.account.Account;
import org.openpress.account.Person;
import org.openpress.journal.Editor;
import org.openpress.journal.Journals;
import org.openpress.journal.Submission;
import org.openpress.journal.Submissions;
import org.openpress.work.Work;

/**
 * What a person claims of a name in the byline of a published work
 * (note doc/identity-2.txt, IDENT-2, 4).  Every method works within
 * a transaction of the caller's; Identities is the way in.
 */
final class Claims {

    static final String CONFIRMED = "confirmed";
    static final String DECLINED = "declined";

    private Claims() {
    }

    /** Puts on each attribution of a work the claim that waits on it. */
    static void attach(DatabaseSession session, List attributions,
                       int workNo) {
        Claim asked = new Claim();
        asked.setWorkNo(workNo);
        List waiting = session.query("claim.waiting", asked, Claim.class);
        for (int i = 0; i < waiting.size(); i++) {
            Claim claim = (Claim) waiting.get(i);
            Attribution attribution = Identities.at(attributions,
                    String.valueOf(claim.getPlace()));
            if (attribution != null) {
                attribution.setClaim(claim);
            }
        }
    }

    /** Why not, in words for the claimant; null if they may (4.1). */
    static String objection(DatabaseSession session, Account account,
                            Work work, String place) {
        List attributions = Identities.attributions(session,
                                                    work.getWorkNo());
        Attribution attribution = Identities.at(attributions, place);
        if (attribution == null) {
            return "This article has no author at that place.";
        }
        if (attribution.getPersonNo() != null) {
            return "This author is identified with a person already.";
        }
        int personNo = account.getPersonNo();
        if (attribution.getClaim() != null) {
            return attribution.getClaim().getPersonNo() == personNo
                    ? "You have said so already; the editors have yet to"
                      + " answer."
                    : "Somebody has said this author is them; the editors"
                      + " have yet to answer.";
        }
        for (int i = 0; i < attributions.size(); i++) {
            Attribution other = (Attribution) attributions.get(i);
            if (other.getPersonNo() != null
                    && other.getPersonNo().intValue() == personNo) {
                return "You are identified with another author of this"
                       + " article.";
            }
            if (other.getClaim() != null
                    && other.getClaim().getPersonNo() == personNo) {
                return "You have said that another author of this article"
                       + " is you.";
            }
        }
        Claim asked = new Claim();
        asked.setWorkNo(work.getWorkNo());
        asked.setPlace(attribution.getPlace());
        asked.setPersonNo(personNo);
        if (!session.query("claim.declined", asked, Claim.class).isEmpty()) {
            return "The editors have declined this before; please write"
                   + " to them.";
        }
        return null;
    }

    /** Stores a claim found in order and tells the editors (4.2). */
    static Claim claim(DatabaseSession session, JobQueue mail,
                       Account account, Work work, String place) {
        Attribution attribution = Identities.at(Identities.attributions(
                session, work.getWorkNo()), place);
        Claim made = (Claim) session.queryOne("claim.nextNumber", null,
                                              Claim.class);
        made.setWorkNo(attribution.getWorkNo());
        made.setRevisionNo(attribution.getRevisionNo());
        made.setPlace(attribution.getPlace());
        made.setPersonNo(account.getPersonNo());
        session.update("claim.insert", made);
        Person asked = new Person();
        asked.setPersonNo(account.getPersonNo());
        String claimant = ((Person) session.queryOne("person.byNumber",
                asked, Person.class)).getName();
        Submission submission = Submissions.ofWork(session,
                                                   work.getWorkNo());
        List editors = Journals.editors(session, submission.getJournalNo());
        for (int i = 0; i < editors.size(); i++) {
            Editor editor = (Editor) editors.get(i);
            // The editors of a work are not its submitter (REVIEW-1).
            if (editor.getPersonNo() == submission.getPersonNo()) {
                continue;
            }
            Map letter = about("claim-made", submission, attribution);
            letter.put("to", editor.getAddress());
            letter.put("name", editor.getName());
            letter.put("claimant", claimant);
            queue(session, mail, letter);
        }
        return made;
    }

    /**
     * Records how the identification an editor has just made of a
     * name answers the claim that waited on it, and tells the
     * claimant (4.3).
     *
     * @param person whom the name is now identified with; null for
     *               nobody
     * @return whether the claim was confirmed
     */
    static boolean answer(DatabaseSession session, JobQueue mail,
                          Attribution attribution, PersonRecord person,
                          Account editor, Submission submission) {
        Claim claim = attribution.getClaim();
        boolean confirmed = person != null
                && person.getPersonNo() == claim.getPersonNo();
        claim.setOutcome(confirmed ? CONFIRMED : DECLINED);
        claim.setAnsweredBy(editor.getPersonNo());
        session.update("claimOutcome.insert", claim);
        Account theirs = (Account) session.queryOne(
                "identification.account", claim, Account.class);
        if (theirs != null) {
            Map letter = about("claim-answered", submission, attribution);
            letter.put("to", theirs.getAddress());
            letter.put("name", claim.getPersonName());
            letter.put("outcome", claim.getOutcome());
            if (confirmed) {
                letter.put("person", person.getHandle());
            }
            queue(session, mail, letter);
        }
        return confirmed;
    }

    private static Map about(String message, Submission submission,
                             Attribution attribution) {
        Map letter = new HashMap();
        letter.put("message", message);
        letter.put("written", attribution.getName());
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
