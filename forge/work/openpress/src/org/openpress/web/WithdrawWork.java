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

import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Form;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.journal.Submissions;
import org.openpress.journal.Withdrawal;
import org.openpress.journal.Withdrawals;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The page on which the author of a paper withdraws it, or asks the
 * editors to release it once its proof is passed for press, and on
 * which the withdrawal is afterwards read and an editor releases the
 * paper, at /works/PREFIX/NUMBER/withdrawal (note doc/withdrawal.txt,
 * WITHDRAW-1, 4 and 5).
 */
public class WithdrawWork implements Action {

    private static final String[] FIELDS = { "words", "agreed" };

    private Works works;
    private Submissions submissions;
    private Withdrawals withdrawals;
    private Accounts accounts;
    private Templates templates;

    public WithdrawWork(Works works, Submissions submissions,
                        Withdrawals withdrawals, Accounts accounts,
                        Templates templates) {
        this.works = works;
        this.submissions = submissions;
        this.withdrawals = withdrawals;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Account reader = SignedIn.account(request, accounts);
        if (reader == null) {
            // Whatever the address: an editor comes here from a
            // letter (4.1).
            return SignedIn.signInFirst(request, request.getPath());
        }
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        if (work == null) {
            return Response.notFound();
        }
        String address = "/works/" + work.getHandle() + "/withdrawal";
        List revisions = work.getRevisions();
        Map values = new HashMap();
        values.put("work", work);
        values.put("current", revisions.get(revisions.size() - 1));
        values.put("submission", submissions.ofWork(work.getWorkNo()));
        // Once there is a withdrawal the address shows it, to the
        // author and the editors of the work (4.5).
        Withdrawal withdrawal = withdrawals.read(reader, work);
        if (withdrawal != null) {
            // One of them releases the paper, if its author asked
            // (5.1).
            boolean mayRelease = withdrawals.mayRelease(reader, work);
            Form form = mayRelease ? new Form(request, new String[0]) : null;
            if (mayRelease && "POST".equals(request.getMethod())
                    && form.isAcceptable()) {
                form.accepted();
                // Null if it was released or published meanwhile;
                // the page says which.
                withdrawals.release(reader, work);
                return Response.redirect(address);
            }
            values.put("withdrawal", withdrawal);
            values.put("wordsHtml",
                       WriteReview.rendered(withdrawal.getWords(), 3));
            values.put("mayRelease", new Boolean(mayRelease));
            values.put("published",
                       new Boolean(Work.PUBLISHED.equals(work.getState())));
            values.put("form", form);
            return Response.html(templates.render("work/withdrawn.html",
                                                  values));
        }
        String occasion = withdrawals.occasion(reader, work);
        if (occasion == null) {
            return Response.notFound();
        }
        Form form = new Form(request, FIELDS);
        if ("POST".equals(request.getMethod())) {
            String words = form.getText("words");
            Map objections = withdrawals.objections(occasion,
                    form.getText("agreed"), words);
            for (Iterator i = objections.keySet().iterator(); i.hasNext();) {
                String field = (String) i.next();
                form.refuse(field, (String) objections.get(field));
            }
            if (form.isAcceptable()) {
                form.accepted();
                // Null if the paper has moved on meanwhile; the
                // address then says how things stand, or that there
                // is nothing here.
                withdrawals.withdraw(reader, work, words);
                return Response.redirect(address);
            }
        }
        values.put("occasion", occasion);
        values.put("form", form);
        return Response.html(templates.render("work/withdraw.html", values));
    }
}
