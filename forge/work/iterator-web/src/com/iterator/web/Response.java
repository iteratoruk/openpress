/*
 * iterator-web: answering requests from the web.
 * Copyright (C) 2000 Iterator Ltd.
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
package com.iterator.web;

import java.util.Map;

import com.iterator.commons.literal.ObjectLiteral;

/**
 * What is sent back for a request: a status, a content type and a
 * text.  A response is whole when it is made and is never changed.
 *
 * <pre>
 *     return Response.html(templates.render("work/show.html", values));
 *     return Response.xml(channel);
 *     return Response.notFound();
 * </pre>
 */
public class Response {

    private int status;
    private String contentType;
    private String text;

    /**
     * @param status HTTP's number
     * @param contentType the type alone, "text/html", without a
     *        character set
     * @exception IllegalArgumentException if the type or the text
     *            is missing
     */
    public Response(int status, String contentType, String text) {
        if (contentType == null) {
            throw new IllegalArgumentException(
                    "a response needs a content type");
        }
        if (text == null) {
            throw new IllegalArgumentException("a response needs a text");
        }
        this.status = status;
        this.contentType = contentType;
        this.text = text;
    }

    /** A page of HTML. */
    public static Response html(String text) {
        return new Response(200, "text/html", text);
    }

    /** Plain text. */
    public static Response text(String text) {
        return new Response(200, "text/plain", text);
    }

    /** XML. */
    public static Response xml(String text) {
        return new Response(200, "text/xml", text);
    }

    /** An object literal, for another program to read. */
    public static Response literal(Map object) {
        return new Response(200, "text/x-object-literal",
                         ObjectLiteral.write(object));
    }

    /** The response to a request for a thing that does not exist. */
    public static Response notFound() {
        return new Response(404, "text/html", page("Not Found",
                "There is nothing at this address."));
    }

    /** A plain page for when there is no designed one. */
    static String page(String title, String sentence) {
        return "<html><head><title>" + title + "</title></head>\n"
                + "<body><h1>" + title + "</h1>\n"
                + "<p>" + sentence + "</p></body></html>\n";
    }

    public int getStatus() {
        return status;
    }

    public String getContentType() {
        return contentType;
    }

    public String getText() {
        return text;
    }
}
