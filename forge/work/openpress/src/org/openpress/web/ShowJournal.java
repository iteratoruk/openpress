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

import java.util.HashMap;
import java.util.Map;

import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Accounts;
import org.openpress.journal.Issues;
import org.openpress.journal.Journal;
import org.openpress.journal.Journals;

/**
 * The page of a journal, at /journals/CODE, for anybody: its issues,
 * the latest first (note doc/publication.txt, PUBLISH-1, 6.2).
 */
public class ShowJournal implements Action {

    private Journals journals;
    private Issues issues;
    private Accounts accounts;
    private Templates templates;

    public ShowJournal(Journals journals, Issues issues, Accounts accounts,
                       Templates templates) {
        this.journals = journals;
        this.issues = issues;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Journal journal = journals.named(request.getParameter("journal"));
        if (journal == null) {
            return Response.notFound();
        }
        Map values = new HashMap();
        values.put("journal", journal);
        values.put("issues", issues.ofJournal(journal.getJournalNo()));
        // The ways of its editors, for them alone.
        values.put("mayOpen", new Boolean(issues.mayOpen(
                SignedIn.account(request, accounts), journal)));
        return Response.html(templates.render("journal/show.html", values));
    }
}
