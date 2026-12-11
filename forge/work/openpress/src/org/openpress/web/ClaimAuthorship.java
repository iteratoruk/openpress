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
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Where a reader says that a name in the byline of a published
 * article is theirs (note doc/identity-2.txt, IDENT-2, 4.5).
 */
public class ClaimAuthorship implements Action {

    private static final String[] FIELDS = { "place" };

    private Works works;
    private Identities identities;
    private Accounts accounts;
    private Templates templates;

    public ClaimAuthorship(Works works, Identities identities,
                           Accounts accounts, Templates templates) {
        this.works = works;
        this.identities = identities;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        // Only the names of a published article are claimed (4.1).
        if (work == null || identities.attributions(work).isEmpty()) {
            return Response.notFound();
        }
        Account account = SignedIn.account(request, accounts);
        if (account == null) {
            return SignedIn.signInFirst(request, request.getPath());
        }
        Form form = new Form(request, FIELDS);
        if ("POST".equals(request.getMethod())) {
            String place = form.getText("place");
            String objection = identities.claimObjection(account, work,
                                                         place);
            if (objection != null) {
                form.refuse("place", objection);
            }
            if (form.isAcceptable()) {
                form.accepted();
                identities.claim(account, work, place);
                return Response.redirect("/works/" + work.getHandle()
                                         + "/claim");
            }
        }
        // Each name with a button, or with why the reader cannot
        // claim it.
        List attributions = identities.attributions(work);
        List entries = new ArrayList();
        for (int i = 0; i < attributions.size(); i++) {
            Attribution attribution = (Attribution) attributions.get(i);
            Map entry = new HashMap();
            entry.put("it", attribution);
            entry.put("why", identities.claimObjection(account, work,
                    String.valueOf(attribution.getPlace())));
            // A name that is the reader's already leads to where
            // they say it is not (5.6).
            entry.put("mine", new Boolean(attribution.getPersonNo() != null
                    && attribution.getPersonNo().intValue()
                       == account.getPersonNo()));
            entries.add(entry);
        }
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("entries", entries);
        values.put("form", form);
        return Response.html(templates.render("work/claim.html", values));
    }
}
