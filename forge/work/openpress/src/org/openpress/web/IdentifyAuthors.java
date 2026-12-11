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
import org.openpress.journal.Submissions;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page on which the editors of a published work say who its
 * authors are, at /works/PREFIX/NUMBER/authors (note
 * doc/identity.txt, IDENT-1, 7).
 */
public class IdentifyAuthors implements Action {

    private static final String[] FIELDS = {
        "place", "who", "handle", "name"
    };

    private static final String[] CHOICES = {
        Identities.SUBMITTER, Identities.HANDLE, Identities.NEW,
        Identities.NOBODY
    };

    private Works works;
    private Submissions submissions;
    private Identities identities;
    private Accounts accounts;
    private Templates templates;

    public IdentifyAuthors(Works works, Submissions submissions,
                           Identities identities, Accounts accounts,
                           Templates templates) {
        this.works = works;
        this.submissions = submissions;
        this.identities = identities;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        Account account = SignedIn.account(request, accounts);
        // For the editors of a published work, and nobody else (4.2).
        if (work == null || !identities.mayIdentify(account, work)) {
            return Response.notFound();
        }
        Form form = new Form(request, FIELDS);
        String place = form.getText("place");
        String who = form.getText("who");
        boolean sent = "POST".equals(request.getMethod());
        if (sent) {
            Map objections = identities.objections(work, place, who,
                    form.getText("handle"), form.getText("name"));
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            if (form.isAcceptable()) {
                form.accepted();
                identities.identify(account, work, place, who,
                        form.getText("handle"), form.getText("name"));
                return Response.redirect("/works/" + work.getHandle()
                                         + "/authors");
            }
        }
        // Each author with a form of their own; what was typed, and
        // what was wrong with it, goes back into the form it came
        // from (7.2).
        List attributions = identities.attributions(work);
        List entries = new ArrayList();
        for (int i = 0; i < attributions.size(); i++) {
            Attribution attribution = (Attribution) attributions.get(i);
            boolean typed = sent
                    && String.valueOf(attribution.getPlace()).equals(place);
            Map entry = new HashMap();
            entry.put("it", attribution);
            entry.put("handle", typed && form.getText("handle") != null
                    ? form.getText("handle") : "");
            entry.put("name", typed && form.getText("name") != null
                    ? form.getText("name") : attribution.getName());
            Map checked = new HashMap();
            for (int j = 0; j < CHOICES.length; j++) {
                checked.put(CHOICES[j], typed && CHOICES[j].equals(who)
                        ? " checked" : "");
            }
            entry.put("checked", checked);
            entry.put("refusals", typed ? form.getRefusals() : new HashMap());
            entries.add(entry);
        }
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("submitter",
                   submissions.ofWork(work.getWorkNo()).getSubmitter());
        values.put("entries", entries);
        values.put("form", form);
        return Response.html(templates.render("work/authors.html", values));
    }
}
