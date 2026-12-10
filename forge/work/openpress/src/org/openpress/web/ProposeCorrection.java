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
import org.openpress.journal.Correction;
import org.openpress.journal.Corrections;
import org.openpress.journal.Publications;
import org.openpress.journal.Reviews;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page on which a correction of an article is written, shown as
 * it will read, and signed, at /works/PREFIX/NUMBER/correction: by
 * the author, who proposes it, or by one of the editors of the work,
 * whose correction is published as it is signed (note
 * doc/correction.txt, CORRECT-1, 3).
 */
public class ProposeCorrection implements Action {

    private static final String[] FIELDS = { "words", "shown" };

    private Works works;
    private Corrections corrections;
    private Publications publications;
    private Accounts accounts;
    private Templates templates;

    public ProposeCorrection(Works works, Corrections corrections,
                             Publications publications, Accounts accounts,
                             Templates templates) {
        this.works = works;
        this.corrections = corrections;
        this.publications = publications;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        Account reader = SignedIn.account(request, accounts);
        // A correction is made of a published work, by its author or
        // by one of the editors of the work (3.1).
        boolean author = work != null
                         && corrections.mayPropose(reader, work);
        boolean editor = work != null
                         && corrections.mayPublish(reader, work);
        if (!author && !editor) {
            return Response.notFound();
        }
        String address = "/works/" + work.getHandle();
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("article", publications.ofWork(work.getWorkNo()));
        values.put("byEditor", new Boolean(editor));
        values.put("shown", Boolean.FALSE);
        values.put("digest", null);
        values.put("wordsHtml", null);
        values.put("signer", null);
        values.put("form", null);
        // While one the author proposed awaits its answer no other is
        // taken from them (3.4).
        Correction waiting = author ? corrections.pending(work) : null;
        values.put("waiting", waiting);
        if (waiting != null) {
            return Response.html(templates.render("work/correct.html",
                                                  values));
        }
        Form form = new Form(request, FIELDS);
        String words = form.getText("words");
        if ("POST".equals(request.getMethod())) {
            Map objections = corrections.objections(words);
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            if (form.isAcceptable()) {
                String digest = Secret.sha1(Reviews.kept(words));
                boolean signing = request.getParameter("sign") != null;
                if (signing && digest.equals(form.getText("shown"))) {
                    form.accepted();
                    if (editor) {
                        // Published as it is signed (3.6).
                        corrections.correct(reader, work, words);
                        return Response.redirect(address);
                    }
                    Correction proposed = corrections.propose(reader, work,
                                                              words);
                    // Null if another of theirs was taken meanwhile:
                    // this page then leads to that one (3.4).
                    return Response.redirect(proposed == null
                            ? address + "/correction"
                            : address + "/corrections/"
                              + proposed.getAssertionNo());
                }
                // Shown as it will read, and signed only as it was
                // shown (3.3).
                if (signing && form.getText("shown") != null) {
                    form.refuse(Form.WHOLE, "You have changed the correction"
                            + " since it was last shown to you, so it has"
                            + " not been signed.  Here it is as it reads"
                            + " now.");
                }
                values.put("shown", Boolean.TRUE);
                values.put("digest", digest);
                values.put("wordsHtml", WriteReview.rendered(words, 3));
                values.put("signer", accounts.person(reader).getName());
            }
        }
        values.put("form", form);
        return Response.html(templates.render("work/correct.html", values));
    }
}
