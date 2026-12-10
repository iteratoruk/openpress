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
import com.iterator.web.Form;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.journal.Issue;
import org.openpress.journal.Passings;
import org.openpress.journal.Publications;
import org.openpress.journal.Submissions;
import org.openpress.journal.Withdrawals;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page on which one of the editors of a work publishes it, once
 * it has been passed for press, at /works/PREFIX/NUMBER/publication
 * (note doc/publication.txt, PUBLISH-1, 4).
 */
public class PublishWork implements Action {

    private Works works;
    private Submissions submissions;
    private Publications publications;
    private Passings passings;
    private Withdrawals withdrawals;
    private Accounts accounts;
    private Templates templates;

    public PublishWork(Works works, Submissions submissions,
                       Publications publications, Passings passings,
                       Withdrawals withdrawals, Accounts accounts,
                       Templates templates) {
        this.withdrawals = withdrawals;
        this.works = works;
        this.submissions = submissions;
        this.publications = publications;
        this.passings = passings;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Account editor = SignedIn.account(request, accounts);
        if (editor == null) {
            // Whatever the address: the editors come here from a
            // letter (4.1).
            return SignedIn.signInFirst(request, request.getPath());
        }
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        if (work == null) {
            return Response.notFound();
        }
        String address = "/works/" + work.getHandle();
        if (Work.PUBLISHED.equals(work.getState())) {
            return Response.redirect(address);
        }
        if (!publications.mayPublish(editor, work)) {
            return Response.notFound();
        }
        // Nothing is published while the journal has no issue open
        // (4.3).
        Issue issue = publications.destination(work);
        Form form = new Form(request, new String[0]);
        if ("POST".equals(request.getMethod()) && issue != null
                && form.isAcceptable()) {
            form.accepted();
            // Null if it was published meanwhile; its page says so.
            publications.publish(editor, work);
            return Response.redirect(address);
        }
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("form", form);
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("submission", submissions.ofWork(work.getWorkNo()));
        values.put("passing", passings.read(editor, work));
        values.put("issue", issue);
        // Its author may have asked to withdraw it (WITHDRAW-1, 5.1).
        values.put("asked",
                   new Boolean(withdrawals.read(editor, work) != null));
        return Response.html(templates.render("work/publish.html", values));
    }
}
