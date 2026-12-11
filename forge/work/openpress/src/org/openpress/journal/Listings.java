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

import java.util.ArrayList;
import java.util.List;

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;

import org.openpress.account.Account;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Work;

/**
 * The editors' list of what has been submitted to a journal, each
 * paper with whom it lies (note doc/editors-2.txt, EDITOR-2).
 * Nothing is kept for it: every line is worked out from what the
 * other classes of this package store (3.1), and it has no
 * statements of its own.
 */
public class Listings {

    private Database database;

    public Listings(Database database) {
        this.database = database;
    }

    /**
     * Every paper submitted to a journal as one of its editors is to
     * be shown it, the latest submitted first (4.3).
     *
     * @return Listings; null if the reader is not one of the
     *         journal's editors (3.5)
     */
    public List ofJournal(final Account reader, final int journalNo) {
        if (reader == null) {
            return null;
        }
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Editor editor = new Editor();
                editor.setJournalNo(journalNo);
                editor.setPersonNo(reader.getPersonNo());
                if (session.queryOne("editor.one", editor, Editor.class)
                        == null) {
                    return null;
                }
                Submission asked = new Submission();
                asked.setJournalNo(journalNo);
                List submitted = session.query("submission.toJournal", asked,
                                               Submission.class);
                List listings = new ArrayList();
                for (int i = 0; i < submitted.size(); i++) {
                    listings.add(listing(session, reader,
                                         (Submission) submitted.get(i)));
                }
                return listings;
            }
        });
    }

    private static Listing listing(DatabaseSession session, Account reader,
                                   Submission submission) {
        int workNo = submission.getWorkNo();
        Decision asked = new Decision();
        asked.setWorkNo(workNo);
        Listing listing = new Listing();
        listing.setSubmission(submission);
        listing.setState(((Work) session.queryOne("decision.state", asked,
                                                  Work.class)).getState());
        if (!listing.isSettled()) {
            listing.setTypesetting(Typesettings.latest(session, workNo,
                    submission.getRevisionNo()));
        }
        if (Work.PUBLISHED.equals(listing.getState())) {
            listing.setRetracted(Retractions.ofWork(session, workNo) != null);
            listing.setWithheld(Withholdings.ofWork(session, workNo) != null);
        }
        if (submission.getPersonNo() == reader.getPersonNo()) {
            // Not placed, and its requests not counted: an author
            // is shown nothing of them (3.4).
            listing.setOwn(true);
        } else {
            place(session, listing);
        }
        return listing;
    }

    /** With whom the paper lies and what is owed (3.2). */
    private static void place(DatabaseSession session, Listing listing) {
        String state = listing.getState();
        int workNo = listing.getSubmission().getWorkNo();
        Typesetting typesetting = listing.getTypesetting();
        boolean proofFailed = typesetting != null
                && Typesetting.FAILED.equals(typesetting.getOutcome());
        if (Work.WITHDRAWN.equals(state) || Work.REJECTED.equals(state)) {
            lies(listing, Listing.WITH_NOBODY, null);
        } else if (Work.PUBLISHED.equals(state)) {
            if (Corrections.pending(session, workNo) != null) {
                lies(listing, Listing.WITH_EDITORS, Listing.OWED_CORRECTION);
            } else {
                lies(listing, Listing.WITH_NOBODY, null);
            }
        } else if (Work.PASSED.equals(state)) {
            // A withdrawal of a paper still passed for press has
            // been asked for and not answered (WITHDRAW-1, 5).
            lies(listing, Listing.WITH_EDITORS,
                 Withdrawals.ofWork(session, workNo) != null
                 ? Listing.OWED_RELEASE : Listing.OWED_PUBLICATION);
        } else if (Work.ACCEPTED.equals(state)) {
            lies(listing, Listing.WITH_AUTHOR,
                 proofFailed ? Listing.OWED_PROOF : Listing.OWED_PASSING);
        } else if (Work.AWAITING_REVISION.equals(state)) {
            lies(listing, Listing.WITH_AUTHOR, Listing.OWED_REVISION);
        } else {
            // Submitted or revised: open for review and decision.
            count(session, listing);
            if (proofFailed) {
                lies(listing, Listing.WITH_AUTHOR, Listing.OWED_PROOF);
            } else if (listing.getYetToAnswer() + listing.getAgreed() > 0) {
                lies(listing, Listing.WITH_REVIEWERS, Listing.OWED_REVIEWS);
            } else {
                lies(listing, Listing.WITH_EDITORS,
                     listing.getReturned() > 0 ? Listing.OWED_DECISION
                                               : Listing.OWED_REVIEWERS);
            }
        }
    }

    private static void lies(Listing listing, String with, String owed) {
        listing.setLiesWith(with);
        listing.setOwed(owed);
    }

    /** Counts the open requests of the paper three ways (3.3). */
    private static void count(DatabaseSession session, Listing listing) {
        List requests = Reviews.ofWork(session,
                                       listing.getSubmission().getWorkNo());
        int yetToAnswer = 0;
        int agreed = 0;
        int returned = 0;
        for (int i = 0; i < requests.size(); i++) {
            ReviewRequest request = (ReviewRequest) requests.get(i);
            if (request.isClosed()) {
                continue;
            }
            if (request.getReview() != null) {
                returned++;
            } else if (ReviewRequest.AGREED.equals(request.getStanding())) {
                agreed++;
            } else if (ReviewRequest.ASKED.equals(request.getStanding())) {
                yetToAnswer++;
            }
        }
        listing.setYetToAnswer(yetToAnswer);
        listing.setAgreed(agreed);
        listing.setReturned(returned);
    }
}
