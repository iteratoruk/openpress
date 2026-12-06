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
import org.openpress.journal.Submission;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesettings;

/**
 * What has been submitted to a journal, for its editors, at
 * /journals/CODE/submissions (note doc/editors.txt, EDITOR-1).  The
 * route gives the code as the parameter "journal".
 */
public class ShowSubmissions implements Action {

    private Journals journals;
    private Submissions submissions;
    private Accounts accounts;
    private Typesettings typesettings;
    private Templates templates;

    public ShowSubmissions(Journals journals, Submissions submissions,
                           Accounts accounts, Typesettings typesettings,
                           Templates templates) {
        this.journals = journals;
        this.submissions = submissions;
        this.accounts = accounts;
        this.typesettings = typesettings;
        this.templates = templates;
    }

    public Response answer(Request request) {
        Journal journal = journals.named(request.getParameter("journal"));
        Account account = SignedIn.account(request, accounts);
        // The editors' business only; to anybody else there is no such
        // page (3.2).
        if (journal == null || account == null
                || !journals.isEditor(account.getPersonNo(),
                                      journal.getJournalNo())) {
            return Response.notFound();
        }
        List submitted = submissions.toJournal(journal.getJournalNo());
        List lines = new ArrayList();
        for (int i = 0; i < submitted.size(); i++) {
            Submission submission = (Submission) submitted.get(i);
            Map line = new HashMap();
            line.put("submission", submission);
            // The proof of the latest revision, or none yet (3.3).
            line.put("typesetting", typesettings.latest(
                    submission.getWorkNo(), submission.getRevisionNo()));
            lines.add(line);
        }
        Map values = new HashMap();
        values.put("journal", journal);
        values.put("lines", lines);
        return Response.html(templates.render("journal/submissions.html",
                                              values));
    }
}
