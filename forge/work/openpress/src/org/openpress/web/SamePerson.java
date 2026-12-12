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
import com.iterator.web.Form;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.identity.Identities;
import org.openpress.identity.PersonRecord;
import org.openpress.identity.Sameness;

/**
 * Where an editor states that two records are one person, and
 * where whoever stated it, or could have, states that they are two
 * people after all (note doc/identity-3.txt, IDENT-3, 8).
 */
public class SamePerson implements Action {

    private static final String[] FIELDS = { "handle", "statement" };

    private Identities identities;
    private Accounts accounts;
    private Templates templates;

    public SamePerson(Identities identities, Accounts accounts,
                      Templates templates) {
        this.identities = identities;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        String handle = request.getParameter("prefix") + "/"
                        + request.getParameter("number");
        PersonRecord record = identities.record(handle);
        // No page for a person with nothing to list (IDENT-1, 6.2).
        if (record == null || identities.articlesOf(
                identities.person(handle)).isEmpty()) {
            return Response.notFound();
        }
        Account account = SignedIn.account(request, accounts);
        if (account == null) {
            return SignedIn.signInFirst(request, request.getPath());
        }
        if (!identities.maySeeSameness(account, record)) {
            return Response.notFound();
        }
        boolean mayJoin = identities.mayJoin(account, record);
        Form form = new Form(request, FIELDS);
        if ("POST".equals(request.getMethod())) {
            String statement = form.getText("statement");
            if (statement != null && statement.trim().length() > 0) {
                // They are two people (7).
                int number = number(statement.trim());
                if (!identities.mayPart(account, number)) {
                    form.refuse("statement", "That has been taken back"
                            + " already, or is not yours to take back.");
                }
                if (form.isAcceptable()) {
                    form.accepted();
                    identities.part(account, number);
                    return Response.redirect("/people/"
                            + identities.person(handle).getHandle());
                }
            } else if (mayJoin) {
                // They are one person (4).
                String why = identities.joinObjection(account, record,
                        form.getText("handle"));
                if (why != null) {
                    form.refuse("handle", why);
                }
                if (form.isAcceptable()) {
                    form.accepted();
                    identities.join(account, record, form.getText("handle"));
                    return Response.redirect("/people/" + handle + "/same");
                }
            }
        }
        List statements = new ArrayList();
        List standing = identities.sameness(record);
        for (int i = 0; i < standing.size(); i++) {
            Sameness same = (Sameness) standing.get(i);
            Map entry = new HashMap();
            entry.put("it", same);
            entry.put("mayPart", new Boolean(identities.mayPart(account,
                    same.getStatementNo())));
            statements.add(entry);
        }
        Map values = new HashMap();
        values.put("record", record);
        values.put("person", identities.person(handle));
        values.put("statements", statements);
        values.put("none", new Boolean(statements.isEmpty()));
        values.put("mayJoin", new Boolean(mayJoin));
        values.put("form", form);
        return Response.html(templates.render("person/same.html", values));
    }

    /** The number written in a text; 0 if it is no number. */
    private static int number(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
