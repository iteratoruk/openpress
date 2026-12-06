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

import org.openpress.journal.Journals;

/**
 * The first page of the site, which lists the journals (note
 * doc/publication.txt, PUBLISH-1, 6.1).
 */
public class ShowHome implements Action {

    private Journals journals;
    private Templates templates;

    public ShowHome(Journals journals, Templates templates) {
        this.journals = journals;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Map values = new HashMap();
        values.put("journals", journals.all());
        return Response.html(templates.render("home.html", values));
    }
}
