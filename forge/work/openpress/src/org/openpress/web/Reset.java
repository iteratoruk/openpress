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

import org.openpress.account.Resets;

/**
 * The page a reset's link leads to, at which the new password is
 * given (note doc/forgotten.txt, sections 5.2 and 5.3).  The token
 * of the reset is the part of the address named "reset"; "token" is
 * the form's own.
 */
public class Reset implements Action {

    private static final String[] FIELDS = { "password", "passwordAgain" };

    private Resets resets;
    private Templates templates;

    public Reset(Resets resets, Templates templates) {
        this.resets = resets;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        String link = request.getParameter("reset");
        if (!resets.isUsable(link)) {
            return unusable();
        }
        Form form = new Form(request, FIELDS);
        if (request.getMethod().equals("POST")) {
            // The passwords as they were typed, spaces and all.
            Map objections = resets.objections(form.getText("password"),
                    form.getText("passwordAgain"));
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            if (form.isAcceptable()) {
                form.accepted();
                if (resets.use(link, form.getText("password")) == null) {
                    // Somebody used it between our asking and now.
                    return unusable();
                }
                return Response.redirect("/reset/done");
            }
        }
        Map values = new HashMap();
        values.put("form", form);
        values.put("reset", link);
        return Response.html(templates.render("account/reset.html", values));
    }

    private Response unusable() throws Exception {
        return new Response(404, "text/html", templates.render(
                "account/reset-unusable.html", new HashMap()));
    }
}
