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

import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Request;
import com.iterator.web.Response;

/**
 * A page that is the same for everybody who asks: one template,
 * given no values.  In a wiring:
 *
 * <pre>
 *     registerSent: { class: "org.openpress.web.ShowPage",
 *                     args: [{ ref: "templates" },
 *                            "account/sent.html"] },
 * </pre>
 */
public class ShowPage implements Action {

    private Templates templates;
    private String template;

    public ShowPage(Templates templates, String template) {
        this.templates = templates;
        this.template = template;
    }

    public Response answer(Request request) throws Exception {
        return Response.html(templates.render(template, new HashMap()));
    }
}
