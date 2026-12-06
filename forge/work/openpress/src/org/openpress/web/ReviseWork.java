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
import org.openpress.journal.Decisions;
import org.openpress.journal.Reviews;
import org.openpress.journal.Revisions;
import org.openpress.journal.Submissions;
import org.openpress.work.BylineEntry;
import org.openpress.work.Manuscript;
import org.openpress.work.Revision;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page on which the author of a work sends it again, revised:
 * in answer to the editors' decision, with a reply that is shown
 * before it is sent, or to mend a proof, at
 * /works/PREFIX/NUMBER/revision (note doc/revision.txt, REVISE-1, 3
 * to 5).
 */
public class ReviseWork implements Action {

    private static final String[] FIELDS = {
        "title", "abstract", "byline",
        "paper", "bibliography", "figure1", "figure2", "figure3",
        "reply", "shown"
    };

    private Works works;
    private Submissions submissions;
    private Decisions decisions;
    private Revisions revisions;
    private Accounts accounts;
    private Templates templates;

    public ReviseWork(Works works, Submissions submissions,
                      Decisions decisions, Revisions revisions,
                      Accounts accounts, Templates templates) {
        this.works = works;
        this.submissions = submissions;
        this.decisions = decisions;
        this.revisions = revisions;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        Account author = SignedIn.account(request, accounts);
        // Only from its submitter, and only on one of two occasions
        // (3); to anybody else there is no such page (4.1).
        String occasion = work == null ? null
                : revisions.occasion(author, work);
        if (occasion == null) {
            return Response.notFound();
        }
        boolean answering = Revisions.DECISION.equals(occasion);
        String address = "/works/" + work.getHandle();
        Form form = new Form(request, FIELDS);
        boolean posted = "POST".equals(request.getMethod());
        boolean shown = false;
        Map values = new HashMap();
        values.put("digest", null);
        values.put("replyHtml", null);
        if (posted) {
            Manuscript manuscript = new Manuscript();
            PaperForm.texts(form, manuscript);
            String reply = form.getText("reply");
            Map objections = revisions.objections(occasion, reply);
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            // In order but for the files, which are looked at only
            // when the paper is being sent (4.5).
            boolean inOrder = form.isAcceptable();
            boolean sending = request.getParameter("send") != null;
            String digest = Secret.sha1(Reviews.kept(reply));
            String was = form.getText("shown");
            if (inOrder && sending && (!answering || digest.equals(was))) {
                PaperForm.files(request, form, manuscript);
                if (form.isAcceptable()) {
                    form.accepted();
                    // Null if one was taken meanwhile; its page says
                    // how the work then stands (5.2).
                    revisions.revise(author, work, manuscript, reply);
                    return Response.redirect(address);
                }
            } else if (inOrder && sending && was != null) {
                // Sent only as it was shown (4.6).
                form.refuse(Form.WHOLE, "You have changed your reply since"
                        + " it was last shown to you, so nothing has been"
                        + " sent.  Here it is as it reads now.");
            }
            if (answering && inOrder) {
                shown = true;
                values.put("digest", digest);
                values.put("replyHtml", WriteReview.rendered(reply, 3));
            }
        }
        List all = work.getRevisions();
        Revision latest = (Revision) all.get(all.size() - 1);
        List made = decisions.ofWork(work.getWorkNo());
        values.put("form", form);
        values.put("texts", posted ? typed(form) : asItWas(latest));
        values.put("work", work);
        values.put("current", latest);
        values.put("occasion", occasion);
        values.put("submission", submissions.ofWork(work.getWorkNo()));
        // The decision that is being answered.
        values.put("decision", made.isEmpty() ? null
                               : made.get(made.size() - 1));
        values.put("shown", new Boolean(shown));
        values.put("sendable", new Boolean(shown || !answering));
        // A browser cannot be made to choose a file again (SUBMIT-1,
        // 4.5); beside a reply just shown the page says so itself.
        values.put("posted", posted && !shown ? Boolean.TRUE : null);
        return Response.html(templates.render("work/revise.html", values));
    }

    /** What the form held when it was sent. */
    private static Map typed(Form form) {
        String[] names = { "title", "abstract", "byline", "reply" };
        Map texts = new HashMap();
        for (int i = 0; i < names.length; i++) {
            String text = form.getText(names[i]);
            texts.put(names[i], text == null ? "" : text);
        }
        return texts;
    }

    /** The title, abstract and byline of a revision (4.2). */
    private static Map asItWas(Revision revision) {
        StringBuffer byline = new StringBuffer();
        for (int i = 0; i < revision.getByline().size(); i++) {
            byline.append(((BylineEntry) revision.getByline().get(i))
                                  .getName()).append('\n');
        }
        Map texts = new HashMap();
        texts.put("title", revision.getTitle());
        texts.put("abstract", revision.getAbstract() == null ? ""
                              : revision.getAbstract());
        texts.put("byline", byline.toString());
        texts.put("reply", "");
        return texts;
    }
}
