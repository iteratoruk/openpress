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

import com.iterator.commons.secret.Secret;
import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Form;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.journal.Decision;
import org.openpress.journal.Decisions;
import org.openpress.journal.Reply;
import org.openpress.journal.Review;
import org.openpress.journal.ReviewRequest;
import org.openpress.journal.Reviews;
import org.openpress.journal.Revisions;
import org.openpress.journal.Submissions;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page on which one of the editors of a work decides on it: sees
 * how its reviews stand, writes to the author, is shown the decision
 * as it will read, and signs it, at /works/PREFIX/NUMBER/decision
 * (note doc/decision.txt, DECISION-1, 3 to 5).
 */
public class DecideWork implements Action {

    private static final String[] FIELDS = { "decision", "words", "shown" };

    private static final String[] DECISIONS = {
        Decision.ACCEPT, Decision.REVISE, Decision.REJECT
    };

    private Works works;
    private Submissions submissions;
    private Reviews reviews;
    private Decisions decisions;
    private Revisions revisions;
    private Accounts accounts;
    private Templates templates;

    public DecideWork(Works works, Submissions submissions, Reviews reviews,
                      Decisions decisions, Revisions revisions,
                      Accounts accounts, Templates templates) {
        this.revisions = revisions;
        this.works = works;
        this.submissions = submissions;
        this.reviews = reviews;
        this.decisions = decisions;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        Account reader = SignedIn.account(request, accounts);
        // A decision is the business of the editors of the work, of
        // whom an editor who submitted it is not one (3.1, 3.2).
        if (work == null || !reviews.mayAsk(reader, work)) {
            return Response.notFound();
        }
        String address = "/works/" + work.getHandle();
        List made = decisions.ofWork(work.getWorkNo());
        int last = made.isEmpty() ? 0
                : ((Decision) made.get(made.size() - 1)).getAssertionNo();
        if (!decisions.isOpen(work)) {
            // Decided already: on to the decision that stands.
            return Response.redirect(last == 0 ? address
                    : address + "/decisions/" + last);
        }
        Form form = new Form(request, FIELDS);
        String decision = form.getText("decision");
        String words = form.getText("words");
        List requests = reviews.ofWork(work.getWorkNo());
        Map values = new HashMap();
        values.put("shown", Boolean.FALSE);
        values.put("digest", null);
        values.put("decided", null);
        values.put("wordsHtml", null);
        values.put("editor", null);
        values.put("reports", null);
        values.put("told", null);
        values.put("released", null);
        if ("POST".equals(request.getMethod())) {
            Map objections = decisions.objections(decision, words);
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            if (form.isAcceptable()) {
                String digest = Secret.sha1(decision + "\n"
                                            + Reviews.kept(words));
                boolean signing = request.getParameter("sign") != null;
                if (signing && digest.equals(form.getText("shown"))) {
                    form.accepted();
                    Decision signed = decisions.decide(reader, work,
                                                       decision, words);
                    // Null if another editor decided meanwhile: this
                    // page then sends on to the decision that stands
                    // (5.3).
                    return Response.redirect(signed == null
                            ? address + "/decision"
                            : address + "/decisions/"
                              + signed.getAssertionNo());
                }
                // Shown as it will read, and signed only as it was
                // shown (4.4, 4.5).
                if (signing && form.getText("shown") != null) {
                    form.refuse(Form.WHOLE, "You have changed the decision"
                            + " since it was last shown to you, so it has"
                            + " not been signed.  Here it is as it reads"
                            + " now.");
                }
                // What will follow, by the rule of 5.6.
                int reports = 0;
                int released = 0;
                for (int i = 0; i < requests.size(); i++) {
                    ReviewRequest asked = (ReviewRequest) requests.get(i);
                    Review review = asked.getReview();
                    String standing = asked.getStanding();
                    if (review != null && review.getAssertionNo() > last) {
                        reports++;
                    } else if (review == null && !asked.isClosed()
                            && (ReviewRequest.AGREED.equals(standing)
                                || ReviewRequest.ASKED.equals(standing))) {
                        released++;
                    }
                }
                values.put("shown", Boolean.TRUE);
                values.put("digest", digest);
                values.put("decided", WriteReview.words(decision));
                values.put("wordsHtml", WriteReview.rendered(words, 3));
                values.put("editor", accounts.person(reader).getName());
                values.put("reports", counted(reports, "report", "reports"));
                values.put("told", capital(counted(reports, "reviewer",
                                                   "reviewers")));
                values.put("released", counted(released, "person", "people"));
            }
        }
        Map checked = new HashMap();
        for (int i = 0; i < DECISIONS.length; i++) {
            checked.put(DECISIONS[i],
                        DECISIONS[i].equals(decision) ? " checked" : "");
        }
        List revisions = work.getRevisions();
        values.put("form", form);
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("submission", submissions.ofWork(work.getWorkNo()));
        values.put("requests", requests);
        // The reply that came with the revision now to be decided on
        // (REVISE-1, 7.4).
        List replies = this.revisions.ofWork(work.getWorkNo());
        Reply reply = replies.isEmpty() ? null
                : (Reply) replies.get(replies.size() - 1);
        values.put("reply", reply != null && reply.getRevisionNo()
                == work.getRevisions().size()
                ? reply : null);
        values.put("checked", checked);
        return Response.html(templates.render("work/decide.html", values));
    }

    /** "no reports", "1 report", "2 reports". */
    private static String counted(int number, String one, String many) {
        return (number == 0 ? "no" : String.valueOf(number)) + " "
               + (number == 1 ? one : many);
    }

    private static String capital(String words) {
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }
}
