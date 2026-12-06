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
import org.openpress.journal.Reply;
import org.openpress.journal.Revisions;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page of an author's reply, for the editors of the work and for
 * the author, at /works/PREFIX/NUMBER/replies/N (note
 * doc/revision.txt, REVISE-1, 7).  The number is the part of the
 * address named "reply".
 */
public class ShowReply implements Action {

    private Works works;
    private Revisions revisions;
    private Accounts accounts;
    private Templates templates;

    public ShowReply(Works works, Revisions revisions, Accounts accounts,
                     Templates templates) {
        this.works = works;
        this.revisions = revisions;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        // Whoever is not signed in is asked to before anything is
        // looked up, so that the answer says nothing of what is at the
        // address (7.2): the editor comes here from a letter.
        Account reader = SignedIn.account(request, accounts);
        if (reader == null) {
            return SignedIn.signInFirst(request, request.getPath());
        }
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        int number;
        try {
            number = Integer.parseInt(request.getParameter("reply"));
        } catch (NumberFormatException e) {
            return Response.notFound();
        }
        Reply reply = work == null ? null
                : revisions.read(reader, work, number);
        if (reply == null) {
            return Response.notFound();
        }
        List all = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", all.get(all.size() - 1));
        values.put("reply", reply);
        values.put("wordsHtml", WriteReview.rendered(reply.getWords(), 3));
        return Response.html(templates.render("work/reply.html", values));
    }
}
