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

import org.openpress.citation.ArticleEntry;
import org.openpress.journal.Article;
import org.openpress.journal.Publications;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The entry of an article for BibTeX, at
 * /works/PREFIX/NUMBER/article.bib (note doc/citation.txt, CITE-1, 5).
 */
public class ShowBibtex implements Action {

    private Works works;
    private Publications publications;

    public ShowBibtex(Works works, Publications publications) {
        this.works = works;
        this.publications = publications;
    }

    public Response answer(Request request) {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        if (work == null) {
            return Response.notFound();
        }
        // A paper that is not published has no reference (5.1).
        Article article = publications.ofWork(work.getWorkNo());
        if (article == null) {
            return Response.notFound();
        }
        return Response.text(ArticleEntry.of(article));
    }
}
