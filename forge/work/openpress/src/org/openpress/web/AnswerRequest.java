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
import org.openpress.journal.ReviewRequest;
import org.openpress.journal.Reviews;
import org.openpress.journal.Submissions;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page a request's link leads to, at which whoever was asked to
 * review a paper says yes or no, at /review/TOKEN (note
 * doc/review.txt, REVIEW-1, 5).  The token of the request is the part
 * of the address named "request"; "token" is the form's own.
 */
public class AnswerRequest implements Action {

    private static final String[] FIELDS = { "answer" };

    private static final String YES = "yes";
    private static final String NO = "no";

    private Reviews reviews;
    private Works works;
    private Submissions submissions;
    private Accounts accounts;
    private Templates templates;

    public AnswerRequest(Reviews reviews, Works works,
                         Submissions submissions, Accounts accounts,
                         Templates templates) {
        this.reviews = reviews;
        this.works = works;
        this.submissions = submissions;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        String link = request.getParameter("request");
        // First whether it is a link at all, so that nobody signs in
        // for nothing (5.1); then who asks (5.2); then whether it is a
        // link for them (5.3).
        if (reviews.usable(link, null) == null) {
            return unusable();
        }
        Account account = SignedIn.account(request, accounts);
        if (account == null) {
            return SignedIn.signInFirst(request, "/review/" + link);
        }
        ReviewRequest asked = reviews.usable(link, account);
        if (asked == null) {
            return unusable();
        }
        Form form = new Form(request, FIELDS);
        if ("POST".equals(request.getMethod())) {
            String answer = form.getText("answer");
            if (!YES.equals(answer) && !NO.equals(answer)) {
                form.refuse("answer", "Please choose one of the two.");
            }
            if (form.isAcceptable()) {
                form.accepted();
                if (reviews.answer(link, account, YES.equals(answer))
                        == null) {
                    // Somebody answered it between our asking and now.
                    return unusable();
                }
                return Response.redirect(YES.equals(answer)
                        ? "/works/" + asked.getHandle() : "/review/declined");
            }
        }
        Work work = works.find(asked.getHandle());
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("form", form);
        values.put("link", link);
        values.put("request", asked);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("submission", submissions.ofWork(work.getWorkNo()));
        return Response.html(templates.render("review/answer.html", values));
    }

    private Response unusable() throws Exception {
        return new Response(404, "text/html", templates.render(
                "review/unusable.html", new HashMap()));
    }
}
