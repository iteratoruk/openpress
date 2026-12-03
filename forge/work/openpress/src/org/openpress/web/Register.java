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

import com.iterator.bind.Binder;
import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Form;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Accounts;
import org.openpress.account.Registration;

/**
 * Asking for an account, at /register (note ACCOUNT-1, section 8):
 * GET shows the form and POST takes it.  A form in order is stored
 * and the browser sent to /register/sent, whether or not the
 * address has an account already.
 */
public class Register implements Action {

    private static final String[] FIELDS = {
        "name", "address", "password", "passwordAgain"
    };

    private Accounts accounts;
    private Templates templates;
    private Binder binder;

    public Register(Accounts accounts, Templates templates, Binder binder) {
        this.accounts = accounts;
        this.templates = templates;
        this.binder = binder;
    }

    public Response answer(Request request) throws Exception {
        Form form = new Form(request, FIELDS);
        if (request.getMethod().equals("POST")) {
            Registration asked = new Registration();
            form.bind(binder, asked);
            // The passwords are taken as they were typed, spaces
            // and all, and not as the binder would tidy them.
            asked.setPassword(form.getText("password"));
            String again = form.getText("passwordAgain");
            asked.setPasswordAgain(again == null ? "" : again);

            Map objections = accounts.objections(asked);
            for (Iterator i = objections.entrySet().iterator();
                    i.hasNext();) {
                Map.Entry objection = (Map.Entry) i.next();
                form.refuse((String) objection.getKey(),
                            (String) objection.getValue());
            }
            if (form.isAcceptable()) {
                accounts.register(asked);
                form.accepted();
                return Response.redirect("/register/sent");
            }
        }
        Map values = new HashMap();
        values.put("form", form);
        return Response.html(templates.render("account/register.html",
                                              values));
    }
}
