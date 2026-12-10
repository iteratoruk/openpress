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

import com.iterator.web.Action;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.journal.Article;
import org.openpress.journal.Publications;
import org.openpress.journal.Submissions;
import org.openpress.journal.Withholdings;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The proof and the log of a typesetting, at
 * /works/PREFIX/NUMBER/typeset/TYPESETTING/NAME, sent as files to
 * whoever may see the work (note TYPESET-1, 6.4).
 */
public class ShowTypeset implements Action {

    /** The log's name, the same for every typesetting (6.1). */
    private static final String LOG = "typeset.log";

    private Works works;
    private Submissions submissions;
    private Publications publications;
    private Withholdings withholdings;
    private Accounts accounts;
    private Typesettings typesettings;
    private FileStore store;

    public ShowTypeset(Works works, Submissions submissions,
                       Publications publications,
                       Withholdings withholdings, Accounts accounts,
                       Typesettings typesettings, FileStore store) {
        this.withholdings = withholdings;
        this.publications = publications;
        this.works = works;
        this.submissions = submissions;
        this.accounts = accounts;
        this.typesettings = typesettings;
        this.store = store;
    }

    public Response answer(Request request) {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        if (work == null) {
            return Response.notFound();
        }
        // Nothing typeset is sent of a work whose text the press
        // withholds, to anybody: the page of the article says why
        // (WITHHOLD-1, 4.1).
        if (withholdings.ofWork(work.getWorkNo()) != null) {
            return Response.redirect("/works/" + work.getHandle());
        }
        // The PDF of an article is anybody's; the rest is for those
        // who may see the record of the work (PUBLISH-1, 5.3).
        boolean privy = submissions.maySee(
                SignedIn.account(request, accounts), work);
        Article article = publications.ofWork(work.getWorkNo());
        if (!privy && article == null) {
            return Response.notFound();
        }
        Typesetting typesetting = numbered(request.getParameter("typesetting"));
        if (typesetting == null
                || typesetting.getWorkNo() != work.getWorkNo()) {
            return Response.notFound();
        }
        String name = request.getParameter("name");
        if (!privy && (article.getTypesettingNo()
                       != typesetting.getTypesettingNo()
                       || LOG.equals(name))) {
            return Response.notFound();
        }
        String kept = "typeset/" + typesetting.getTypesettingNo() + "/";
        if (LOG.equals(name)) {
            return Response.file("text/plain", store.file(kept + LOG));
        }
        if (name != null && name.equals(typesetting.getProof())) {
            return Response.file("application/pdf", store.file(kept + name));
        }
        return Response.notFound();
    }

    /** The typesetting a part of the address names, or null. */
    private Typesetting numbered(String text) {
        if (text == null || text.length() == 0 || text.length() > 9) {
            return null;
        }
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isDigit(text.charAt(i))) {
                return null;
            }
        }
        return typesettings.numbered(Integer.parseInt(text));
    }
}
