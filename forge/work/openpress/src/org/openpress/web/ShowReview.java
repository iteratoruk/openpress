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
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.journal.Review;
import org.openpress.journal.Reviews;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page of a review that has been returned, for the editors of
 * the work and whoever signed it, at /works/PREFIX/NUMBER/reviews/N
 * (note doc/review-2.txt, REVIEW-2, 6).  The number is the part of
 * the address named "review".
 */
public class ShowReview implements Action {

    private Works works;
    private Reviews reviews;
    private Accounts accounts;
    private Templates templates;

    public ShowReview(Works works, Reviews reviews, Accounts accounts,
                      Templates templates) {
        this.works = works;
        this.reviews = reviews;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        // Whoever is not signed in is asked to before anything is
        // looked up, so that the answer says nothing of what is at the
        // address (6.2): the editor comes here from a letter.
        Account reader = SignedIn.account(request, accounts);
        if (reader == null) {
            return SignedIn.signInFirst(request, request.getPath());
        }
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        int number;
        try {
            number = Integer.parseInt(request.getParameter("review"));
        } catch (NumberFormatException e) {
            return Response.notFound();
        }
        Review review = work == null ? null
                                     : reviews.read(reader, work, number);
        if (review == null) {
            return Response.notFound();
        }
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("review", review);
        values.put("recommended",
                   WriteReview.words(review.getRecommendation()));
        values.put("reportHtml",
                   WriteReview.rendered(review.getReport(), 3));
        values.put("noteHtml", WriteReview.rendered(review.getNote(), 3));
        return Response.html(templates.render("review/show.html", values));
    }
}
