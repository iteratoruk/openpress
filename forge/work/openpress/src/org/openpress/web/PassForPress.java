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
import org.openpress.journal.Passing;
import org.openpress.journal.Passings;
import org.openpress.typeset.Typesetting;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page on which the author of an accepted paper passes its proof
 * for press, on the terms of publication, and on which the passing
 * is read afterwards, at /works/PREFIX/NUMBER/press (note
 * doc/press.txt, PRESS-1, 5 and 6).
 */
public class PassForPress implements Action {

    private static final String[] FIELDS = { "agreed", "shown" };

    private Works works;
    private Passings passings;
    private Accounts accounts;
    private Templates templates;

    public PassForPress(Works works, Passings passings, Accounts accounts,
                        Templates templates) {
        this.works = works;
        this.passings = passings;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Account reader = SignedIn.account(request, accounts);
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        // The passing of a published work is anybody's to read
        // (PUBLISH-1, 5.5).
        boolean published = work != null
                && Work.PUBLISHED.equals(work.getState());
        if (reader == null && !published) {
            // Whatever the address: an editor comes here from a
            // letter (6.2).
            return SignedIn.signInFirst(request, request.getPath());
        }
        if (work == null) {
            return Response.notFound();
        }
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("termsHtml", WriteReview.rendered(Passings.terms(), 2));

        // Once passed, the passing, for those who may read it (6).
        Passing passing = passings.read(reader, work);
        if (passing != null) {
            values.put("passing", passing);
            values.put("published", new Boolean(published));
            values.put("termsHtml",
                       WriteReview.rendered(passing.getWords(), 2));
            return Response.html(templates.render("work/passed.html",
                                                  values));
        }
        // Until then the page is its submitter's alone (5.1).
        if (!passings.awaited(reader, work)) {
            return Response.notFound();
        }
        Typesetting typesetting = passings.typesetting(work);
        boolean proof = typesetting != null
                && Typesetting.TYPESET.equals(typesetting.getOutcome());
        // What this page shows, and so what may be passed from it
        // (5.4).
        String digest = !proof ? null
                : Secret.sha1(typesetting.getTypesettingNo() + "\n"
                              + Passings.terms());
        Form form = new Form(request, FIELDS);
        if ("POST".equals(request.getMethod()) && proof) {
            Map objections = passings.objections(form.getText("agreed"));
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            if (form.isAcceptable()
                    && !digest.equals(form.getText("shown"))) {
                form.refuse(Form.WHOLE, "The proof has changed since this"
                        + " page was shown to you, so nothing has been"
                        + " passed.  Here it is as it now is.");
            }
            if (form.isAcceptable()) {
                form.accepted();
                // Null if it was passed meanwhile; the page of the
                // work says how it then stands (5.6).
                passings.pass(reader, work, typesetting.getTypesettingNo());
                return Response.redirect("/works/" + work.getHandle());
            }
        }
        values.put("form", form);
        values.put("typesetting", typesetting);
        values.put("proof", new Boolean(proof));
        values.put("digest", digest);
        return Response.html(templates.render("work/press.html", values));
    }
}
