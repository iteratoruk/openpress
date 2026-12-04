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

import org.openpress.account.Resets;

/**
 * The page at which the holder of an account says that its password
 * is forgotten (note doc/forgotten.txt, section 5.1).
 */
public class Forgotten implements Action {

    private static final String[] FIELDS = { "address" };

    private Resets resets;
    private Templates templates;

    public Forgotten(Resets resets, Templates templates) {
        this.resets = resets;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Form form = new Form(request, FIELDS);
        if (request.getMethod().equals("POST")) {
            form.require("address");
            if (form.isAcceptable()) {
                form.accepted();
                // Whatever came of it, the answer is the one (3.3).
                resets.ask(form.getText("address"));
                return Response.redirect("/forgotten/sent");
            }
        }
        Map values = new HashMap();
        values.put("form", form);
        return Response.html(templates.render("account/forgotten.html",
                                              values));
    }
}
