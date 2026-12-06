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
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.journal.Decision;
import org.openpress.journal.Decisions;
import org.openpress.journal.Revisions;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page of a decision, for the person who submitted the work and
 * for its editors: what was decided, the editor's words, and the
 * reports that go with it, at /works/PREFIX/NUMBER/decisions/N (note
 * doc/decision.txt, DECISION-1, 7).  The number is the part of the
 * address named "decision".
 */
public class ShowDecision implements Action {

    private Works works;
    private Decisions decisions;
    private Revisions revisions;
    private Accounts accounts;
    private Templates templates;

    public ShowDecision(Works works, Decisions decisions,
                        Revisions revisions, Accounts accounts,
                        Templates templates) {
        this.revisions = revisions;
        this.works = works;
        this.decisions = decisions;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        // Whoever is not signed in is asked to before anything is
        // looked up, so that the answer says nothing of what is at the
        // address (7.2): the author comes here from a letter.
        Account reader = SignedIn.account(request, accounts);
        if (reader == null) {
            return SignedIn.signInFirst(request, request.getPath());
        }
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        int number;
        try {
            number = Integer.parseInt(request.getParameter("decision"));
        } catch (NumberFormatException e) {
            return Response.notFound();
        }
        Decision decision = work == null ? null
                : decisions.read(reader, work, number);
        if (decision == null) {
            return Response.notFound();
        }
        // The reports and nothing else of the reviews (7.3).
        List reports = new ArrayList();
        for (int i = 0; i < decision.getReports().size(); i++) {
            Map report = new HashMap();
            report.put("number", new Integer(i + 1));
            report.put("html", WriteReview.rendered(
                    (String) decision.getReports().get(i), 4));
            reports.add(report);
        }
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("decision", decision);
        values.put("decided", WriteReview.words(decision.getDecision()));
        values.put("wordsHtml", WriteReview.rendered(decision.getWords(), 3));
        values.put("reports", reports);
        // The way to answer it, for the author while it is the
        // decision the work awaits a revised paper for (REVISE-1, 4.1).
        List made = decisions.ofWork(work.getWorkNo());
        values.put("mayRevise", new Boolean(
                Revisions.DECISION.equals(
                        this.revisions.occasion(reader, work))
                && ((Decision) made.get(made.size() - 1)).getAssertionNo()
                   == decision.getAssertionNo()));
        // What follows acceptance, for the author until the paper is
        // passed for press (PRESS-1, 5.1).
        values.put("mayFinish", new Boolean(Revisions.FINAL.equals(
                this.revisions.occasion(reader, work))));
        return Response.html(templates.render("work/decision.html", values));
    }
}
