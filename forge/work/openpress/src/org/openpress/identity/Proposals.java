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

import com.iterator.sql.DatabaseSession;

import org.openpress.account.Account;
import org.openpress.account.Person;
import org.openpress.journal.Submission;
import org.openpress.journal.Submissions;
import org.openpress.work.Work;

/**
 * What the submitter of a work proposes of its authors (note
 * doc/identity-2.txt, IDENT-2, 3).  Every method works within a
 * transaction of the caller's; Identities is the way in.
 */
final class Proposals {

    /** The states in which a proposal is taken (3.1). */
    private static final String[] STATES = {
        "accepted", "passed for press", "published"
    };

    private Proposals() {
    }

    static boolean mayPropose(DatabaseSession session, Account account,
                              Work work) {
        if (account == null || work == null) {
            return false;
        }
        Submission submission = Submissions.ofWork(session,
                                                   work.getWorkNo());
        if (submission == null
                || submission.getPersonNo() != account.getPersonNo()) {
            return false;
        }
        for (int i = 0; i < STATES.length; i++) {
            if (STATES[i].equals(work.getState())) {
                return true;
            }
        }
        return false;
    }

    /**
     * The byline of the latest revision, with what stands proposed
     * of each name (3.2, 3.3).
     */
    static List proposed(DatabaseSession session, Work work) {
        Attribution asked = new Attribution();
        asked.setWorkNo(work.getWorkNo());
        asked.setRevisionNo(Submissions.ofWork(session,
                work.getWorkNo()).getRevisionNo());
        List names = session.query("attribution.ofRevision", asked,
                                   Attribution.class);
        attach(session, names, asked);
        return names;
    }

    /**
     * Puts on each of the attributions of a revision what stands
     * proposed of it; nothing where "nobody" stands.
     */
    static void attach(DatabaseSession session, List attributions,
                       Attribution ofRevision) {
        List standing = session.query("proposal.standing", ofRevision,
                                      Proposal.class);
        for (int i = 0; i < standing.size(); i++) {
            Proposal proposal = (Proposal) standing.get(i);
            Attribution attribution = Identities.at(attributions,
                    String.valueOf(proposal.getPlace()));
            if (attribution == null
                    || Identities.NOBODY.equals(proposal.getWho())) {
                continue;
            }
            if (proposal.getPersonNo() != null) {
                Person asked = new Person();
                asked.setPersonNo(proposal.getPersonNo().intValue());
                proposal.setPersonName(((Person) session.queryOne(
                        "person.byNumber", asked, Person.class)).getName());
                PersonRecord record = Identities.byNumber(session,
                        proposal.getPersonNo().intValue());
                proposal.setHandle(record == null ? null
                                                  : record.getHandle());
            }
            attribution.setProposal(proposal);
        }
    }

    /** As Identities.objections, for the submitter (3.4). */
    static Map objections(DatabaseSession session, Work work, String place,
                          String who, String handle, String name) {
        Map objections = new HashMap();
        List names = proposed(session, work);
        Attribution attribution = Identities.at(names, place);
        if (attribution == null) {
            objections.put("place",
                           "This paper has no author at that place.");
            return objections;
        }
        Proposal stands = attribution.getProposal();
        Integer personNo = null;
        if (Identities.SUBMITTER.equals(who)) {
            personNo = new Integer(Submissions.ofWork(session,
                    work.getWorkNo()).getPersonNo());
        } else if (Identities.HANDLE.equals(who)) {
            personNo = Identities.ofHandle(session, handle, objections);
        } else if (Identities.NEW.equals(who)) {
            Identities.nameObjections(name, objections);
            if (objections.isEmpty() && stands != null
                    && Identities.NEW.equals(stands.getWho())
                    && name.trim().equals(stands.getName())) {
                objections.put("who",
                               "That is what you have proposed already.");
            }
        } else if (Identities.NOBODY.equals(who)) {
            if (stands == null) {
                objections.put("who", "Nothing is proposed for this author"
                                      + " as it is.");
            }
        } else {
            objections.put("who", "Please say who this author is.");
        }
        for (int i = 0; personNo != null && i < names.size(); i++) {
            Attribution other = (Attribution) names.get(i);
            if (other.getProposal() == null || !personNo.equals(
                    other.getProposal().getPersonNo())) {
                continue;
            }
            objections.put("who", other == attribution
                    ? "That is what you have proposed already."
                    : "You have proposed that person for another author"
                      + " of this paper.");
        }
        return objections;
    }

    /** Stores a proposal that has been found in order. */
    static Proposal propose(DatabaseSession session, Account submitter,
                            Work work, String place, String who,
                            String handle, String name) {
        Attribution attribution = Identities.at(proposed(session, work),
                                                place);
        Proposal made = (Proposal) session.queryOne("proposal.nextNumber",
                                                    null, Proposal.class);
        made.setWorkNo(attribution.getWorkNo());
        made.setRevisionNo(attribution.getRevisionNo());
        made.setPlace(attribution.getPlace());
        made.setWho(who);
        if (Identities.SUBMITTER.equals(who)) {
            made.setPersonNo(new Integer(submitter.getPersonNo()));
        } else if (Identities.HANDLE.equals(who)) {
            made.setPersonNo(new Integer(Identities.byHandle(session,
                    handle.trim()).getPersonNo()));
        } else if (Identities.NEW.equals(who)) {
            made.setName(name.trim());
        }
        made.setMadeBy(submitter.getPersonNo());
        session.update("proposal.insert", made);
        return made;
    }
}
