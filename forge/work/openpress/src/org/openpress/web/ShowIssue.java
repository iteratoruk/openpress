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
import java.util.Map;

import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.journal.Issue;
import org.openpress.journal.Issues;
import org.openpress.journal.Publications;

/**
 * The page of an issue of a journal, at /journals/CODE/VOLUME/ISSUE,
 * for anybody: its articles in the order of their numbers (note
 * doc/publication.txt, PUBLISH-1, 6.3).
 */
public class ShowIssue implements Action {

    private Issues issues;
    private Publications publications;
    private Templates templates;

    public ShowIssue(Issues issues, Publications publications,
                     Templates templates) {
        this.issues = issues;
        this.publications = publications;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        int volume = number(request.getParameter("volume"));
        int number = number(request.getParameter("issue"));
        Issue issue = volume < 0 || number < 0 ? null
                : issues.numbered(request.getParameter("journal"), volume,
                                  number);
        if (issue == null) {
            return Response.notFound();
        }
        Map values = new HashMap();
        values.put("issue", issue);
        values.put("articles", publications.ofIssue(issue.getIssueNo()));
        return Response.html(templates.render("journal/issue.html", values));
    }

    /** A number from 1 as an address gives it; -1 if it is none. */
    private static int number(String text) {
        try {
            int number = Integer.parseInt(text);
            return number > 0 ? number : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
