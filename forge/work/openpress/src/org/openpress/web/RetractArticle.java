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
import org.openpress.journal.Publications;
import org.openpress.journal.Retraction;
import org.openpress.journal.Retractions;
import org.openpress.journal.Reviews;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page on which one of the editors of a work retracts its
 * article, and on which anybody afterwards reads the notice, at
 * /works/PREFIX/NUMBER/retraction (note doc/retraction.txt,
 * RETRACT-1, 3 and 4.1).
 */
public class RetractArticle implements Action {

    private static final String[] FIELDS = { "words", "shown" };

    private Works works;
    private Retractions retractions;
    private Publications publications;
    private Accounts accounts;
    private Templates templates;

    public RetractArticle(Works works, Retractions retractions,
                          Publications publications, Accounts accounts,
                          Templates templates) {
        this.works = works;
        this.retractions = retractions;
        this.publications = publications;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        if (work == null) {
            return Response.notFound();
        }
        String address = "/works/" + work.getHandle() + "/retraction";
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("article", publications.ofWork(work.getWorkNo()));
        // Once the article is retracted the notice is anybody's
        // (4.1).
        Retraction retraction = retractions.ofWork(work.getWorkNo());
        if (retraction != null) {
            values.put("retraction", retraction);
            values.put("noticeHtml",
                       WriteReview.rendered(retraction.getWords(), 3));
            values.put("day",
                       ShowCorrection.day(retraction.getAssertedAt()));
            return Response.html(templates.render("work/retraction.html",
                                                  values));
        }
        // Until then there is a form, for the editors of the work
        // once it is published (3.1).
        Account reader = SignedIn.account(request, accounts);
        if (!retractions.mayRetract(reader, work)) {
            return Response.notFound();
        }
        values.put("shown", Boolean.FALSE);
        values.put("digest", null);
        values.put("noticeHtml", null);
        values.put("signer", null);
        Form form = new Form(request, FIELDS);
        String words = form.getText("words");
        if ("POST".equals(request.getMethod())) {
            Map objections = retractions.objections(words);
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            if (form.isAcceptable()) {
                String digest = Secret.sha1(Reviews.kept(words));
                boolean signing = request.getParameter("sign") != null;
                if (signing && digest.equals(form.getText("shown"))) {
                    form.accepted();
                    // Null if another editor signed one meanwhile:
                    // the address then shows that one (3.4).
                    retractions.retract(reader, work, words);
                    return Response.redirect(address);
                }
                // Shown as it will read, and signed only as it was
                // shown (3.3).
                if (signing && form.getText("shown") != null) {
                    form.refuse(Form.WHOLE, "You have changed the notice"
                            + " since it was last shown to you, so it has"
                            + " not been signed.  Here it is as it reads"
                            + " now.");
                }
                values.put("shown", Boolean.TRUE);
                values.put("digest", digest);
                values.put("noticeHtml", WriteReview.rendered(words, 3));
                values.put("signer", accounts.person(reader).getName());
            }
        }
        values.put("form", form);
        return Response.html(templates.render("work/retract.html", values));
    }
}
