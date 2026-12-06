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
import com.iterator.text.Markup;
import com.iterator.web.Action;
import com.iterator.web.Form;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.journal.Review;
import org.openpress.journal.Reviews;
import org.openpress.journal.Rounds;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page on which somebody who agreed to review a paper writes
 * their review, is shown it as it will read, and signs it, at
 * /works/PREFIX/NUMBER/review (note doc/review-2.txt, REVIEW-2, 3 to
 * 5).
 */
public class WriteReview implements Action {

    private static final String[] FIELDS = {
        "recommendation", "report", "note", "shown"
    };

    private static final String[] RECOMMENDATIONS = {
        Review.ACCEPT, Review.REVISE, Review.REJECT
    };

    private Works works;
    private Reviews reviews;
    private Rounds rounds;
    private Accounts accounts;
    private Templates templates;

    public WriteReview(Works works, Reviews reviews, Rounds rounds,
                       Accounts accounts, Templates templates) {
        this.rounds = rounds;
        this.works = works;
        this.reviews = reviews;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        Account reader = SignedIn.account(request, accounts);
        if (work == null || reader == null) {
            return Response.notFound();
        }
        String address = "/works/" + work.getHandle();
        if (reviews.awaited(reader, work) == null) {
            // Whoever has returned theirs is sent on to it; to anybody
            // else there is no such page (3.2).
            Review returned = reviews.returnedBy(reader, work);
            return returned == null ? Response.notFound()
                    : Response.redirect(address + "/reviews/"
                                        + returned.getAssertionNo());
        }
        Form form = new Form(request, FIELDS);
        String recommendation = form.getText("recommendation");
        String report = form.getText("report");
        String note = form.getText("note");
        Map values = new HashMap();
        values.put("shown", Boolean.FALSE);
        values.put("digest", null);
        values.put("recommended", null);
        values.put("reportHtml", null);
        values.put("noteHtml", null);
        if ("POST".equals(request.getMethod())) {
            Map objections = reviews.reviewObjections(recommendation, report,
                                                      note);
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            if (form.isAcceptable()) {
                String digest = digest(recommendation, report, note);
                boolean signing = request.getParameter("sign") != null;
                if (signing && digest.equals(form.getText("shown"))) {
                    form.accepted();
                    Review signed = reviews.sign(reader, work,
                                                 recommendation, report, note);
                    // Null if it was signed meanwhile from another
                    // window: this page then knows where to send them.
                    return Response.redirect(signed == null
                            ? address + "/review"
                            : address + "/reviews/"
                              + signed.getAssertionNo());
                }
                // Shown as it will read, and signed only as it was
                // shown (4.4, 4.5).
                if (signing && form.getText("shown") != null) {
                    form.refuse(Form.WHOLE, "You have changed your review"
                            + " since it was last shown to you, so it has"
                            + " not been signed.  Here it is as it reads"
                            + " now.");
                }
                values.put("shown", Boolean.TRUE);
                values.put("digest", digest);
                values.put("recommended", words(recommendation));
                values.put("reportHtml", rendered(report, 4));
                values.put("noteHtml", rendered(note, 4));
            }
        }
        Map checked = new HashMap();
        for (int i = 0; i < RECOMMENDATIONS.length; i++) {
            checked.put(RECOMMENDATIONS[i],
                    RECOMMENDATIONS[i].equals(recommendation) ? " checked"
                                                              : "");
        }
        List revisions = work.getRevisions();
        values.put("form", form);
        values.put("work", work);
        // The way to the earlier rounds of a revised paper (ROUND-1,
        // 5.4).
        values.put("hasRounds",
                   new Boolean(!rounds.read(reader, work).isEmpty()));
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("checked", checked);
        return Response.html(templates.render("review/write.html", values));
    }

    /**
     * The mark of a review as it was shown: the SHA-1 of what would
     * be kept of it (4.5; 5.2).
     */
    private static String digest(String recommendation, String report,
                                 String note) {
        return Secret.sha1(recommendation + "\n" + Reviews.kept(note)
                           + "\n\n" + Reviews.kept(report));
    }

    /** What a recommendation asks of the editors, in words. */
    static String words(String recommendation) {
        if (Review.ACCEPT.equals(recommendation)) {
            return "accept the paper";
        }
        if (Review.REVISE.equals(recommendation)) {
            return "ask the author to revise it";
        }
        return "reject it";
    }

    /**
     * A report or a note as it reads (TEXT-1), its headings beginning
     * at that level; null for one that is empty.
     */
    static String rendered(String text, int level) {
        String kept = Reviews.kept(text);
        return kept.length() == 0 ? null : new Markup(level).toHtml(kept);
    }
}
