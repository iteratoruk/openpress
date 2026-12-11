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
import org.openpress.identity.Proposal;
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
        "place", "who", "handle", "name", "reason"
    };

    private static final String[] CHOICES = {
        Identities.SUBMITTER, Identities.HANDLE, Identities.NEW,
        Identities.NOBODY, Identities.CLAIMANT, Identities.UPHOLD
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
        // The editors of a published work identify (4.2); its
        // submitter proposes, at the same address (IDENT-2, 3.6);
        // nobody else is shown anything.
        boolean editing = work != null
                && identities.mayIdentify(account, work);
        if (!editing && (work == null
                         || !identities.mayPropose(account, work))) {
            return Response.notFound();
        }
        Form form = new Form(request, FIELDS);
        String place = form.getText("place");
        String who = form.getText("who");
        boolean sent = "POST".equals(request.getMethod());
        if (sent) {
            // To uphold what stands against an objection is an
            // answer of its own (IDENT-2, 5.3).
            boolean upholding = editing && Identities.UPHOLD.equals(who);
            Map objections = upholding
                    ? identities.upholdObjections(work, place,
                                                  form.getText("reason"))
                    : editing
                    ? identities.objections(work, place, who,
                            form.getText("handle"), form.getText("name"))
                    : identities.proposalObjections(work, place, who,
                            form.getText("handle"), form.getText("name"));
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            if (form.isAcceptable()) {
                form.accepted();
                if (upholding) {
                    identities.uphold(account, work, place,
                                      form.getText("reason"));
                } else if (editing) {
                    identities.identify(account, work, place, who,
                            form.getText("handle"), form.getText("name"));
                } else {
                    identities.propose(account, work, place, who,
                            form.getText("handle"), form.getText("name"));
                }
                return Response.redirect("/works/" + work.getHandle()
                                         + "/authors");
            }
        }
        // Each author with a form of their own; what was typed, and
        // what was wrong with it, goes back into the form it came
        // from (7.2).  A form nothing was typed in is set to what
        // the submitter proposes (IDENT-2, 3.5).
        List attributions = editing ? identities.attributions(work)
                                    : identities.proposed(work);
        List entries = new ArrayList();
        for (int i = 0; i < attributions.size(); i++) {
            Attribution attribution = (Attribution) attributions.get(i);
            Proposal proposal = attribution.getProposal();
            boolean typed = sent
                    && String.valueOf(attribution.getPlace()).equals(place);
            String chosen = typed ? who
                    : proposal == null ? null : proposal.getWho();
            String handle = typed ? form.getText("handle")
                    : proposal == null ? null : proposal.getHandle();
            String name = typed ? form.getText("name")
                    : proposal == null ? null : proposal.getName();
            Map entry = new HashMap();
            entry.put("it", attribution);
            entry.put("handle", handle == null
                    || !(typed || Identities.HANDLE.equals(chosen))
                    ? "" : handle);
            entry.put("name", name == null ? attribution.getName() : name);
            entry.put("reason", typed && form.getText("reason") != null
                    ? form.getText("reason") : "");
            Map checked = new HashMap();
            for (int j = 0; j < CHOICES.length; j++) {
                checked.put(CHOICES[j], CHOICES[j].equals(chosen)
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
        // A final copy may still come, and what is proposed is not
        // carried to it (IDENT-2, 3.3).
        values.put("mayRevise",
                   new Boolean("accepted".equals(work.getState())));
        values.put("entries", entries);
        values.put("form", form);
        return Response.html(templates.render(editing
                ? "work/authors.html" : "work/propose.html", values));
    }
}
