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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Response;
import com.iterator.web.Request;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.journal.Decision;
import org.openpress.journal.Decisions;
import org.openpress.journal.Reply;
import org.openpress.journal.Reviews;
import org.openpress.journal.Revisions;
import org.openpress.journal.Rounds;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Revision;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page of a work, at /works/PREFIX/NUMBER (note doc/pages.txt).
 * The route gives the two halves of the handle as the parameters
 * "prefix" and "number".
 */
public class ShowWork implements Action {

    private Works works;
    private Submissions submissions;
    private Reviews reviews;
    private Decisions decisions;
    private Revisions revisions;
    private Rounds rounds;
    private Accounts accounts;
    private Typesettings typesettings;
    private Templates templates;

    public ShowWork(Works works, Submissions submissions, Reviews reviews,
                    Decisions decisions, Revisions revisions,
                    Rounds rounds, Accounts accounts,
                    Typesettings typesettings, Templates templates) {
        this.rounds = rounds;
        this.revisions = revisions;
        this.works = works;
        this.submissions = submissions;
        this.reviews = reviews;
        this.decisions = decisions;
        this.accounts = accounts;
        this.typesettings = typesettings;
        this.templates = templates;
    }

    public Response answer(Request request) {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        // Until it is published, a work is the business of its
        // submitter, its editors and its reviewers; to anybody else it
        // is not there (SUBMIT-1, 6.1; REVIEW-1, 6.1).
        Account reader = SignedIn.account(request, accounts);
        if (work == null || !submissions.maySee(reader, work)) {
            return Response.notFound();
        }
        List latestFirst = new ArrayList(work.getRevisions());
        Collections.reverse(latestFirst);
        Map values = new HashMap();
        values.put("work", work);
        Revision current = (Revision) latestFirst.get(0);
        values.put("current", current);
        // The proof of the latest revision, or why there is none
        // (TYPESET-1, 6.3).
        values.put("typesetting", typesettings.latest(work.getWorkNo(),
                current.getRevisionNo()));
        // Each revision with its proof, if it could be typeset
        // (ROUND-1, 6.1).
        List listed = new ArrayList();
        for (int i = 0; i < latestFirst.size(); i++) {
            Revision revision = (Revision) latestFirst.get(i);
            Typesetting latest = typesettings.latest(work.getWorkNo(),
                    revision.getRevisionNo());
            Map entry = new HashMap();
            entry.put("revision", revision);
            entry.put("proof", latest != null
                    && Typesetting.TYPESET.equals(latest.getOutcome())
                    ? latest : null);
            listed.add(entry);
        }
        values.put("revisions", listed);
        // The way to the earlier rounds, for whoever has one to read
        // (ROUND-1, 5.4).
        values.put("hasRounds",
                   new Boolean(!rounds.read(reader, work).isEmpty()));
        values.put("submission", submissions.ofWork(work.getWorkNo()));
        // The way to its reviewers, for its editors alone (REVIEW-1,
        // 3.2).
        values.put("mayAsk", new Boolean(reviews.mayAsk(reader, work)));
        // The way to write a review, for whoever one is awaited of,
        // and to the review they returned (REVIEW-2, 3.3).
        // The way to decide, for its editors while it is open, and to
        // its decisions, for them and its submitter (DECISION-1, 3.2,
        // 7.4).
        values.put("mayDecide", new Boolean(reviews.mayAsk(reader, work)
                                            && decisions.isOpen(work)));
        // The decisions and the author's replies in the order in which
        // they were signed, for the same readers (REVISE-1, 7.4).
        List record = new ArrayList();
        if (decisions.mayRead(reader, work)) {
            List made = decisions.ofWork(work.getWorkNo());
            List replies = revisions.ofWork(work.getWorkNo());
            int d = 0;
            int r = 0;
            while (d < made.size() || r < replies.size()) {
                boolean decision = r == replies.size()
                        || (d < made.size()
                            && ((Decision) made.get(d)).getAssertionNo()
                               < ((Reply) replies.get(r)).getAssertionNo());
                Map entry = new HashMap();
                entry.put("kind", decision ? "decision" : "reply");
                entry.put("it", decision ? made.get(d++) : replies.get(r++));
                record.add(entry);
            }
        }
        values.put("record", record);
        // The way to send it again, for its submitter while a revised
        // paper would be taken (REVISE-1, 4.1).
        String occasion = revisions.occasion(reader, work);
        values.put("occasion", occasion == null ? "" : occasion);
        // The way to its passing for press, for those who may read
        // it (PRESS-1, 6.3).
        values.put("passed", new Boolean(Work.PASSED.equals(work.getState())
                && decisions.mayRead(reader, work)));
        values.put("awaited",
                   new Boolean(reviews.awaited(reader, work) != null));
        values.put("returned", reader == null ? null
                               : reviews.returnedBy(reader, work));
        return Response.html(templates.render("work/show.html", values));
    }
}
