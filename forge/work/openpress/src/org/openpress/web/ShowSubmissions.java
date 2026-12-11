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
package org.openpress.web;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.journal.Journal;
import org.openpress.journal.Journals;
import org.openpress.journal.Listing;
import org.openpress.journal.Listings;

/**
 * What has been submitted to a journal, for its editors, at
 * /journals/CODE/submissions (notes doc/editors.txt, EDITOR-1, and
 * doc/editors-2.txt, EDITOR-2).  The route gives the code as the
 * parameter "journal".
 */
public class ShowSubmissions implements Action {

    private Journals journals;
    private Listings listings;
    private Accounts accounts;
    private Templates templates;

    public ShowSubmissions(Journals journals, Listings listings,
                           Accounts accounts, Templates templates) {
        this.journals = journals;
        this.listings = listings;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) {
        Journal journal = journals.named(request.getParameter("journal"));
        Account account = SignedIn.account(request, accounts);
        // The editors' business only; to anybody else there is no such
        // page (EDITOR-1, 3.2).
        List papers = journal == null || account == null ? null
                      : listings.ofJournal(account, journal.getJournalNo());
        if (papers == null) {
            return Response.notFound();
        }
        // The parts of the list (EDITOR-2, 4.2), each in the order
        // the papers came in.
        List editors = new ArrayList();
        List reviewers = new ArrayList();
        List authors = new ArrayList();
        List finished = new ArrayList();
        List own = new ArrayList();
        for (int i = 0; i < papers.size(); i++) {
            Listing paper = (Listing) papers.get(i);
            List part = finished;
            if (paper.isOwn()) {
                part = own;
            } else if (Listing.WITH_EDITORS.equals(paper.getLiesWith())) {
                part = editors;
            } else if (Listing.WITH_REVIEWERS.equals(paper.getLiesWith())) {
                part = reviewers;
            } else if (Listing.WITH_AUTHOR.equals(paper.getLiesWith())) {
                part = authors;
            }
            part.add(paper);
        }
        Map values = new HashMap();
        values.put("journal", journal);
        values.put("papers", papers);
        values.put("editors", editors);
        values.put("reviewers", reviewers);
        values.put("authors", authors);
        values.put("finished", finished);
        values.put("own", own);
        return Response.html(templates.render("journal/submissions.html",
                                              values));
    }
}
