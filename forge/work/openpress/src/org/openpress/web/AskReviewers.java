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
import org.openpress.journal.Decisions;
import org.openpress.journal.ReviewRequest;
import org.openpress.journal.Reviews;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Who has been asked to review a work, and the form by which one of
 * its editors asks another, at /works/PREFIX/NUMBER/reviewers (note
 * doc/review.txt, REVIEW-1, 3).
 */
public class AskReviewers implements Action {

    private static final String[] FIELDS = { "name", "address" };

    private Works works;
    private Reviews reviews;
    private Decisions decisions;
    private Accounts accounts;
    private Templates templates;

    public AskReviewers(Works works, Reviews reviews, Decisions decisions,
                        Accounts accounts, Templates templates) {
        this.works = works;
        this.reviews = reviews;
        this.decisions = decisions;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        Account account = SignedIn.account(request, accounts);
        // Who reviews a paper is its editors' secret, and an editor
        // who submitted it is not one of them (3.1, 3.2).
        if (work == null || !reviews.mayAsk(account, work)) {
            return Response.notFound();
        }
        String page = "/works/" + work.getHandle() + "/reviewers";
        Form form = new Form(request, FIELDS);
        String again = request.getParameter("again");
        if ("POST".equals(request.getMethod()) && again != null) {
            // The button beside an earlier reviewer (ROUND-1, 3.2).
            ReviewRequest earlier = null;
            List askable = reviews.askable(work);
            for (int i = 0; i < askable.size(); i++) {
                ReviewRequest one = (ReviewRequest) askable.get(i);
                if (String.valueOf(one.getRequestNo()).equals(again)) {
                    earlier = one;
                }
            }
            if (earlier == null) {
                form.refuse(Form.WHOLE, "That person cannot be asked again"
                        + " from here now.  Perhaps they have been asked"
                        + " since you opened this page.");
            }
            if (form.isAcceptable()) {
                form.accepted();
                reviews.askAgain(account, work, earlier.getRequestNo());
                return Response.redirect(page);
            }
        } else if ("POST".equals(request.getMethod())) {
            Map objections = reviews.objections(work, form.getText("name"),
                                                form.getText("address"));
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            if (form.isAcceptable()) {
                form.accepted();
                reviews.ask(account, work, form.getText("name"),
                            form.getText("address"));
                return Response.redirect(page);
            }
        }
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("requests", reviews.ofWork(work.getWorkNo()));
        values.put("form", form);
        // No form for a work on which nobody can be asked (DECISION-1,
        // 6.2).
        values.put("open", new Boolean(decisions.isOpen(work)));
        // Those who reviewed an earlier revision and are not asked
        // now (ROUND-1, 3.2).
        values.put("askable", reviews.askable(work));
        return Response.html(templates.render("work/reviewers.html",
                                              values));
    }
}
