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

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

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
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page of one correction of an article, at
 * /works/PREFIX/NUMBER/corrections/N: for anybody once it is
 * published, and until then for its author and the editors of the
 * work, one of whom publishes or declines it here (note
 * doc/correction.txt, CORRECT-1, 4 and 5.4).
 */
public class ShowCorrection implements Action {

    private static final String[] FIELDS = { "answer", "reason" };

    private static final String[] ANSWERS = {
        Corrections.PUBLISH, Corrections.DECLINE
    };

    private Works works;
    private Corrections corrections;
    private Publications publications;
    private Accounts accounts;
    private Templates templates;

    public ShowCorrection(Works works, Corrections corrections,
                          Publications publications, Accounts accounts,
                          Templates templates) {
        this.works = works;
        this.corrections = corrections;
        this.publications = publications;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Account reader = SignedIn.account(request, accounts);
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        int number;
        try {
            number = Integer.parseInt(request.getParameter("correction"));
        } catch (NumberFormatException e) {
            number = -1;
        }
        Correction correction = work == null || number < 0 ? null
                : corrections.read(reader, work, number);
        if (correction == null) {
            // Whoever is not signed in is asked to, whatever the
            // address, so that the answer says nothing of what is at
            // it: an editor comes here from a letter (4.1).
            return reader == null
                    ? SignedIn.signInFirst(request, request.getPath())
                    : Response.notFound();
        }
        String standing = correction.getStanding();
        // One of the editors of the work answers it, once (4.2, 4.6).
        boolean mayAnswer = Correction.PROPOSED.equals(standing)
                            && corrections.mayPublish(reader, work);
        Map values = new HashMap();
        values.put("form", null);
        values.put("checked", null);
        if (mayAnswer) {
            Form form = new Form(request, FIELDS);
            String answer = form.getText("answer");
            String reason = form.getText("reason");
            if ("POST".equals(request.getMethod())) {
                Map objections = corrections.answerObjections(answer,
                                                              reason);
                for (Iterator i = objections.keySet().iterator();
                        i.hasNext();) {
                    String field = (String) i.next();
                    form.refuse(field, (String) objections.get(field));
                }
                if (form.isAcceptable()) {
                    form.accepted();
                    if (Corrections.PUBLISH.equals(answer)) {
                        corrections.publish(reader, work, number);
                    } else {
                        corrections.decline(reader, work, number, reason);
                    }
                    // Back here, where it says how the correction now
                    // stands: also if another editor answered it
                    // meanwhile (4.6).
                    return Response.redirect("/works/" + work.getHandle()
                                             + "/corrections/" + number);
                }
            }
            Map checked = new HashMap();
            for (int i = 0; i < ANSWERS.length; i++) {
                checked.put(ANSWERS[i],
                            ANSWERS[i].equals(answer) ? " checked" : "");
            }
            values.put("form", form);
            values.put("checked", checked);
        }
        List revisions = work.getRevisions();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("article", publications.ofWork(work.getWorkNo()));
        values.put("correction", correction);
        values.put("wordsHtml",
                   WriteReview.rendered(correction.getWords(), 3));
        values.put("reasonHtml",
                   WriteReview.rendered(correction.getReason(), 3));
        values.put("day", Correction.PUBLISHED.equals(standing)
                          ? day(correction.getAnsweredAt()) : null);
        values.put("mayAnswer", new Boolean(mayAnswer));
        // The way to propose another, for the author of one that was
        // declined.
        values.put("mayPropose", new Boolean(
                Correction.DECLINED.equals(standing)
                && corrections.mayPropose(reader, work)
                && corrections.pending(work) == null));
        return Response.html(templates.render("work/correction.html",
                                              values));
    }

    /** A day as a published correction bears it: 31 January 2000. */
    static String day(Date when) {
        SimpleDateFormat day = new SimpleDateFormat("d MMMM yyyy",
                                                    Locale.UK);
        day.setTimeZone(TimeZone.getTimeZone("GMT"));
        return day.format(when);
    }
}
