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

import org.openpress.account.Accounts;
import org.openpress.journal.Submissions;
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
    private Accounts accounts;
    private Templates templates;

    public ShowWork(Works works, Submissions submissions, Accounts accounts,
                    Templates templates) {
        this.works = works;
        this.submissions = submissions;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        // Until it is published, a work is its submitter's and its
        // editors' business; to anybody else it is not there (SUBMIT-1,
        // 6.1).
        if (work == null || !submissions.maySee(
                SignedIn.account(request, accounts), work)) {
            return Response.notFound();
        }
        List revisions = new ArrayList(work.getRevisions());
        Collections.reverse(revisions);
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(0));
        values.put("revisions", revisions);
        values.put("submission", submissions.ofWork(work.getWorkNo()));
        return Response.html(templates.render("work/show.html", values));
    }
}
