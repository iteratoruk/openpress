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
import org.openpress.journal.Round;
import org.openpress.journal.Rounds;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page of the earlier rounds of a work, for those who review it
 * as revised and for its editors: the reports its author was shown
 * and what its author replied, at /works/PREFIX/NUMBER/rounds (note
 * doc/round.txt, ROUND-1, 5).
 */
public class ShowRounds implements Action {

    private Works works;
    private Rounds rounds;
    private Accounts accounts;
    private Templates templates;

    public ShowRounds(Works works, Rounds rounds, Accounts accounts,
                      Templates templates) {
        this.works = works;
        this.rounds = rounds;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        Account reader = SignedIn.account(request, accounts);
        // To whoever has no round to read there is no such page (5.3).
        List read = work == null ? new ArrayList()
                : rounds.read(reader, work);
        if (read.isEmpty()) {
            return Response.notFound();
        }
        List shown = new ArrayList();
        for (int i = 0; i < read.size(); i++) {
            Round round = (Round) read.get(i);
            List reports = new ArrayList();
            for (int j = 0; j < round.getReports().size(); j++) {
                Map report = new HashMap();
                report.put("number", new Integer(j + 1));
                report.put("html", WriteReview.rendered(
                        (String) round.getReports().get(j), 4));
                reports.add(report);
            }
            Map entry = new HashMap();
            entry.put("round", round);
            entry.put("reports", reports);
            entry.put("none", new Boolean(reports.isEmpty()));
            entry.put("replyHtml", round.getReply() == null ? null
                    : WriteReview.rendered(round.getReply(), 4));
            shown.add(entry);
        }
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("rounds", shown);
        return Response.html(templates.render("work/rounds.html", values));
    }
}
