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
import com.iterator.web.Session;

import org.openpress.account.Attempt;
import org.openpress.account.SignIns;

/**
 * The page at which the holder of an account signs in (note
 * ACCOUNT-2, section 6).
 */
public class SignIn implements Action {

    private static final String[] FIELDS = { "address", "password" };

    private SignIns signIns;
    private Templates templates;

    public SignIn(SignIns signIns, Templates templates) {
        this.signIns = signIns;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Form form = new Form(request, FIELDS);
        if (request.getMethod().equals("POST")) {
            form.require("address");
            form.require("password");
            if (form.isAcceptable()) {
                // The password as it was typed, spaces and all.
                Attempt attempt = signIns.attempt(form.getText("address"),
                                                  form.getText("password"));
                if (attempt.isAccepted()) {
                    form.accepted();
                    // Whatever this browser showed us until now is
                    // worth nothing from here on (4.1).
                    Session session = request.renewSession();
                    session.put(SignedIn.ACCOUNT, String.valueOf(
                            attempt.getAccount().getAccountNo()));
                    return Response.redirect("/account");
                }
                // One answer for everything that is wrong (3.2); and
                // one that says nothing of accounts either (5.3).
                form.refuse("form", attempt.isRefusedForNow()
                        ? "There have been too many attempts to sign in"
                          + " with this address.  Please wait a quarter"
                          + " of an hour and try again."
                        : "That address and password do not open an"
                          + " account here.  Please look at both and"
                          + " try again.");
            }
        }
        Map values = new HashMap();
        values.put("form", form);
        return Response.html(templates.render("account/sign-in.html",
                                              values));
    }
}
