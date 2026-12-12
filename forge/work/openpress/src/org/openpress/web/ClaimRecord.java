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
import org.openpress.identity.Identities;
import org.openpress.identity.PersonRecord;
import org.openpress.identity.RecordClaim;

/**
 * Where a reader says that a record the editors made without its
 * person is themselves, and where an editor answers (note
 * doc/identity-2.txt, IDENT-2, 6.4).
 */
public class ClaimRecord implements Action {

    private static final String[] FIELDS = { "answer" };
    private static final String CONFIRM = "confirm";
    private static final String DECLINE = "decline";

    private Identities identities;
    private Accounts accounts;
    private Templates templates;

    public ClaimRecord(Identities identities, Accounts accounts,
                       Templates templates) {
        this.identities = identities;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        String handle = request.getParameter("prefix") + "/"
                        + request.getParameter("number");
        PersonRecord record = identities.record(handle);
        // A record with no page is not claimed either (6.1).
        if (record == null || identities.articlesOf(
                identities.person(handle)).isEmpty()) {
            return Response.notFound();
        }
        Account account = SignedIn.account(request, accounts);
        if (account == null) {
            return SignedIn.signInFirst(request, request.getPath());
        }
        RecordClaim waiting = identities.recordClaim(record);
        // An editor who may answer is shown the claim; anybody
        // else, what they may do themselves.
        boolean answering = identities.mayAnswerRecordClaim(account,
                                                            record);
        String why = identities.recordClaimObjection(account, record);
        Form form = new Form(request, FIELDS);
        if ("POST".equals(request.getMethod())) {
            String answer = form.getText("answer");
            if (!answering) {
                if (why != null) {
                    form.refuse("answer", why);
                }
            } else if (CONFIRM.equals(answer)) {
                String objection = identities.confirmationObjection(record);
                if (objection != null) {
                    form.refuse("answer", objection);
                }
            } else if (!DECLINE.equals(answer)) {
                form.refuse("answer", "Please say which.");
            }
            if (form.isAcceptable()) {
                form.accepted();
                if (answering) {
                    identities.answerRecordClaim(account, record,
                                                 CONFIRM.equals(answer));
                    return Response.redirect("/people/"
                            + identities.person(handle).getHandle());
                }
                identities.claimRecord(account, record);
                return Response.redirect("/people/" + handle + "/claim");
            }
        }
        Map values = new HashMap();
        values.put("record", record);
        // A record with an account is answered for by its holder
        // (IDENT-3, 5.2).
        values.put("held", new Boolean(!identities.isUnclaimed(record)));
        values.put("claim", waiting);
        values.put("answering", new Boolean(answering));
        values.put("why", why);
        values.put("form", form);
        return Response.html(templates.render("person/claim.html", values));
    }
}
