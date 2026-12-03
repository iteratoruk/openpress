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

import org.openpress.account.Account;
import org.openpress.account.Accounts;

/**
 * The link sent to somebody who asked for an account, at
 * /confirm/TOKEN (note ACCOUNT-1, 8.3 and 8.4).  The route gives
 * the token as the parameter "token".  Following the link opens
 * the account, once.
 */
public class Confirm implements Action {

    private Accounts accounts;
    private Templates templates;

    public Confirm(Accounts accounts, Templates templates) {
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Account account = accounts.confirm(request.getParameter("token"));
        Map values = new HashMap();
        if (account == null) {
            return new Response(404, "text/html", templates.render(
                    "account/unconfirmed.html", values));
        }
        values.put("account", account);
        return Response.html(templates.render("account/confirmed.html",
                                              values));
    }
}
