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

import java.io.UnsupportedEncodingException;
import java.util.HashMap;
import java.util.Map;

import com.iterator.commons.log.Log;
import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.search.Finder;
import org.openpress.search.Found;
import org.openpress.search.SearchException;

/**
 * The search of what is published, at /search (note doc/search.txt,
 * SEARCH-1, 4 and 5): a form, and under it the pages that have the
 * words of the parameter "words".
 */
public class Search implements Action {

    /** The most characters taken as words (4.2). */
    private static final int MOST = 200;

    private static final String HEX = "0123456789ABCDEF";

    private Finder finder;
    private Templates templates;
    private Log log;

    public Search(Finder finder, Templates templates, Log log) {
        this.finder = finder;
        this.templates = templates;
        this.log = log;
    }

    public Response answer(Request request) {
        String words = request.getParameter("words");
        words = words == null ? "" : words.trim();
        if (words.length() > MOST) {
            words = words.substring(0, MOST);
        }
        Map values = new HashMap();
        values.put("words", words);
        values.put("found", null);
        values.put("before", null);
        values.put("after", null);
        values.put("unavailable", null);
        // Empty or only spaces is no search (4.4).
        if (words.length() > 0) {
            try {
                Found found = finder.find(words,
                                          page(request.getParameter("page")));
                values.put("found", found);
                if (found.getPage() > 1) {
                    values.put("before", address(words, found.getPage() - 1));
                }
                if (found.getPage() < found.getPages()) {
                    values.put("after", address(words, found.getPage() + 1));
                }
            } catch (SearchException e) {
                // The reader is told that it cannot be used, and
                // whoever looks after the machine why (5.5).
                log.warning("the search did not answer", e);
                values.put("unavailable", "yes");
                return new Response(503, "text/html",
                        templates.render("search/search.html", values));
            }
        }
        return Response.html(templates.render("search/search.html", values));
    }

    /** A page that is no number, or less than 1, is the first (5.3). */
    private static int page(String asked) {
        try {
            return asked == null ? 1 : Math.max(1, Integer.parseInt(asked));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    /**
     * The address of a page of the same search: the words as this
     * site reads them, in UTF-8 (WEB-1, 3.3).
     */
    private static String address(String words, int page) {
        StringBuffer address = new StringBuffer("/search?words=");
        byte[] bytes;
        try {
            bytes = words.getBytes("UTF8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e.toString());
        }
        for (int i = 0; i < bytes.length; i++) {
            int b = bytes[i] & 255;
            if (b >= 'a' && b <= 'z' || b >= 'A' && b <= 'Z'
                    || b >= '0' && b <= '9') {
                address.append((char) b);
            } else {
                address.append('%').append(HEX.charAt(b >> 4))
                       .append(HEX.charAt(b & 15));
            }
        }
        return address.append("&page=").append(page).toString();
    }
}
