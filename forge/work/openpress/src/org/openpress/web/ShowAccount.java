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
import org.openpress.journal.Reviews;
import org.openpress.journal.Submissions;

/**
 * The page of whoever is signed in: who they are to us, what they
 * have submitted, the journals they edit, the papers they review,
 * and the means of signing out (notes ACCOUNT-2, 6.2; SUBMIT-1, 6.3;
 * EDITOR-1, 4; REVIEW-1, 6.2).
 */
public class ShowAccount implements Action {

    private static final String[] NO_FIELDS = {};

    private Accounts accounts;
    private Submissions submissions;
    private Journals journals;
    private Reviews reviews;
    private Templates templates;

    public ShowAccount(Accounts accounts, Submissions submissions,
                       Journals journals, Reviews reviews,
                       Templates templates) {
        this.accounts = accounts;
        this.submissions = submissions;
        this.journals = journals;
        this.reviews = reviews;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Account account = SignedIn.account(request, accounts);
        if (account == null) {
            return Response.redirect("/sign-in");
        }
        Map values = new HashMap();
        values.put("account", account);
        values.put("person", accounts.person(account));
        values.put("form", new Form(request, NO_FIELDS));
        values.put("submissions",
                   submissions.ofPerson(account.getPersonNo()));
        values.put("journals", journals.editedBy(account.getPersonNo()));
        values.put("reviewing", reviews.ofReviewer(account.getPersonNo()));
        return Response.html(templates.render("account/account.html",
                                              values));
    }
}
