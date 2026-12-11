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
import java.util.List;
import java.util.Map;

import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.identity.Identities;
import org.openpress.identity.PersonRecord;

/**
 * The page of a person, at /people/PREFIX/NUMBER (note
 * doc/identity.txt, IDENT-1, 6).
 */
public class ShowPerson implements Action {

    private Identities identities;
    private Templates templates;

    public ShowPerson(Identities identities, Templates templates) {
        this.identities = identities;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        String handle = request.getParameter("prefix") + "/"
                        + request.getParameter("number");
        PersonRecord person = identities.person(handle);
        if (person == null) {
            return Response.notFound();
        }
        // No page for a person with nothing to list (6.2).
        List articles = identities.articlesOf(person);
        if (articles.isEmpty()) {
            return Response.notFound();
        }
        // A handle given to a record that has since been stated to
        // be this person leads to the earliest of theirs (IDENT-2,
        // 6.3).
        if (!handle.equals(person.getHandle())) {
            return Response.redirect("/people/" + person.getHandle());
        }
        Map values = new HashMap();
        // A record made without its person says where to claim it
        // (IDENT-2, 6.4).
        values.put("unclaimed", new Boolean(identities.isUnclaimed(
                identities.record(handle))));
        values.put("person", person);
        values.put("articles", articles);
        return Response.html(templates.render("person/show.html", values));
    }
}
