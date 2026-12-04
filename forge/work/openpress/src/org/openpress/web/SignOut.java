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

import com.iterator.web.Action;
import com.iterator.web.Form;
import com.iterator.web.Request;
import com.iterator.web.Response;
import com.iterator.web.Session;

/**
 * Signing out: the form that every page carries which knows who its
 * reader is, sent by POST with its token (note ACCOUNT-2, 4.4).
 */
public class SignOut implements Action {

    private static final String[] NO_FIELDS = {};

    public Response answer(Request request) throws Exception {
        Form form = new Form(request, NO_FIELDS);
        if (!request.getMethod().equals("POST") || !form.isAcceptable()) {
            // Not the form we showed: nobody is signed out by it.
            return Response.redirect("/account");
        }
        Session session = request.getSession();
        if (session != null) {
            session.end();
        }
        return Response.redirect("/sign-in");
    }
}
