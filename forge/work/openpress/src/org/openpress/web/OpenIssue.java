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
import java.util.Iterator;
import java.util.Map;

import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Form;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.journal.Issue;
import org.openpress.journal.Issues;
import org.openpress.journal.Journal;
import org.openpress.journal.Journals;

/**
 * The page on which an editor of a journal opens its next issue, at
 * /journals/CODE/issues (note doc/publication.txt, PUBLISH-1, 3).
 */
public class OpenIssue implements Action {

    private static final String[] FIELDS = { "next", "year" };

    private Journals journals;
    private Issues issues;
    private Accounts accounts;
    private Templates templates;

    public OpenIssue(Journals journals, Issues issues, Accounts accounts,
                     Templates templates) {
        this.journals = journals;
        this.issues = issues;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Journal journal = journals.named(request.getParameter("journal"));
        Account editor = SignedIn.account(request, accounts);
        // To anybody but its editors there is no such page (3.1).
        if (journal == null || !issues.mayOpen(editor, journal)) {
            return Response.notFound();
        }
        Form form = new Form(request, FIELDS);
        String next = form.getText("next");
        if ("POST".equals(request.getMethod())) {
            Map objections = issues.objections(journal, next,
                                               form.getText("year"));
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            if (form.isAcceptable()) {
                form.accepted();
                issues.open(editor, journal, next, form.getText("year"));
                return Response.redirect("/journals/" + journal.getCode());
            }
        }
        Issue current = issues.current(journal.getJournalNo());
        Map checked = new HashMap();
        checked.put("issue", Issues.NEXT_ISSUE.equals(next) ? " checked" : "");
        checked.put("volume",
                    Issues.NEXT_VOLUME.equals(next) ? " checked" : "");
        Map values = new HashMap();
        values.put("form", form);
        values.put("journal", journal);
        values.put("current", current);
        values.put("checked", checked);
        // The two that may follow the open issue (3.2).
        values.put("nextIssue", current == null ? null
                                : new Integer(current.getIssue() + 1));
        values.put("nextVolume", current == null ? null
                                 : new Integer(current.getVolume() + 1));
        return Response.html(templates.render("journal/issues.html", values));
    }
}
