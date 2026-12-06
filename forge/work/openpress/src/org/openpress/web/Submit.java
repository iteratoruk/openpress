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
import com.iterator.web.Form;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.journal.Journals;
import org.openpress.journal.Submissions;
import org.openpress.work.Manuscript;
import org.openpress.work.Work;

/**
 * The page at which a signed-in author submits a paper to a journal
 * (note SUBMIT-1, 4).
 */
public class Submit implements Action {

    private static final String[] FIELDS = {
        "journal", "title", "abstract", "byline",
        "paper", "bibliography", "figure1", "figure2", "figure3"
    };

    private Submissions submissions;
    private Journals journals;
    private Accounts accounts;
    private Templates templates;

    public Submit(Submissions submissions, Journals journals,
                  Accounts accounts, Templates templates) {
        this.submissions = submissions;
        this.journals = journals;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Account account = SignedIn.account(request, accounts);
        if (account == null) {
            return SignedIn.signInFirst(request, "/submit");
        }
        Form form = new Form(request, FIELDS);
        boolean posted = "POST".equals(request.getMethod());
        if (posted) {
            Manuscript manuscript = new Manuscript();
            texts(form, manuscript);
            PaperForm.files(request, form, manuscript);
            if (form.isAcceptable()) {
                Work work = submissions.submit(account,
                        form.getText("journal"), manuscript);
                form.accepted();
                return Response.redirect("/works/" + work.getHandle());
            }
        }
        String byline = form.getText("byline");
        if (byline == null) {
            byline = accounts.person(account).getName() + "\n";
        }
        Map values = new HashMap();
        values.put("form", form);
        values.put("journals", journals.all());
        values.put("byline", byline);
        // A browser cannot be made to choose a file again (4.5).
        values.put("posted", posted ? Boolean.TRUE : null);
        return Response.html(templates.render("work/submit.html", values));
    }

    /** The journal, and the title, abstract and byline (4.2). */
    private void texts(Form form, Manuscript manuscript) {
        String code = form.getText("journal");
        if (code == null || journals.named(code) == null) {
            form.refuse("journal", "Please choose one of the journals.");
        }
        PaperForm.texts(form, manuscript);
    }
}
