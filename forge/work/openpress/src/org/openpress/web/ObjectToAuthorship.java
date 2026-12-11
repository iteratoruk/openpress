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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Form;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.identity.Attribution;
import org.openpress.identity.Identities;
import org.openpress.identity.Objection;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Where a person says that the name in a byline they are identified
 * with is not theirs (note doc/identity-2.txt, IDENT-2, 5.6).
 */
public class ObjectToAuthorship implements Action {

    private static final String[] FIELDS = { "words" };

    private Works works;
    private Identities identities;
    private Accounts accounts;
    private Templates templates;

    public ObjectToAuthorship(Works works, Identities identities,
                              Accounts accounts, Templates templates) {
        this.works = works;
        this.identities = identities;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        String place = request.getParameter("place");
        Attribution attribution = null;
        List attributions = work == null ? new ArrayList()
                                         : identities.attributions(work);
        for (int i = 0; i < attributions.size(); i++) {
            Attribution one = (Attribution) attributions.get(i);
            if (String.valueOf(one.getPlace()).equals(place)) {
                attribution = one;
            }
        }
        if (attribution == null) {
            return Response.notFound();
        }
        // The reader comes from a letter, so is sent to sign in.
        Account account = SignedIn.account(request, accounts);
        if (account == null) {
            return SignedIn.signInFirst(request, request.getPath());
        }
        // Only the person it is identified with is shown anything.
        if (attribution.getPersonNo() == null || attribution.getPersonNo()
                .intValue() != account.getPersonNo()) {
            return Response.notFound();
        }
        Objection made = identities.objectionAt(work, place);
        Form form = new Form(request, FIELDS);
        if (made == null && "POST".equals(request.getMethod())) {
            Map wrong = identities.wordsObjections(form.getText("words"));
            for (Iterator i = wrong.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) wrong.get(field));
            }
            if (form.isAcceptable()) {
                form.accepted();
                identities.object(account, work, place,
                                  form.getText("words"));
                return Response.redirect("/works/" + work.getHandle()
                        + "/authors/" + attribution.getPlace()
                        + "/objection");
            }
        }
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("it", attribution);
        values.put("objection", made);
        values.put("form", form);
        return Response.html(templates.render("work/object.html", values));
    }
}
