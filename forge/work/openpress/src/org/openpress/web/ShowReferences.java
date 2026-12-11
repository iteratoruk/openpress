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

import java.io.File;

import com.iterator.web.Action;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.journal.Article;
import org.openpress.journal.Publications;
import org.openpress.journal.Withholdings;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The references of an article as a BibTeX file, at
 * /works/PREFIX/NUMBER/references.bib (note doc/citation-2.txt,
 * CITE-2, 6.2, 6.3).
 */
public class ShowReferences implements Action {

    private Works works;
    private Publications publications;
    private Withholdings withholdings;
    private Typesettings typesettings;

    public ShowReferences(Works works, Publications publications,
                          Withholdings withholdings,
                          Typesettings typesettings) {
        this.works = works;
        this.publications = publications;
        this.withholdings = withholdings;
        this.typesettings = typesettings;
    }

    public Response answer(Request request) {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        if (work == null) {
            return Response.notFound();
        }
        Article article = publications.ofWork(work.getWorkNo());
        if (article == null) {
            return Response.notFound();
        }
        // The references are part of the text, and the page of the
        // article says why the text is not sent (6.3).
        if (withholdings.ofWork(work.getWorkNo()) != null) {
            return Response.redirect("/works/" + work.getHandle());
        }
        File references = typesettings.referencesFile(
                article.getTypesettingNo());
        if (references == null) {
            return Response.notFound();
        }
        return Response.file("text/plain", references);
    }
}
