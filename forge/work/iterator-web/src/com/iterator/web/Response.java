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

import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import com.iterator.commons.html.Html;
import com.iterator.commons.literal.ObjectLiteral;

/**
 * What is sent back for a request: a status, a content type and a
 * text, and perhaps headers and cookies.  A response is whole when
 * it is made and is never changed.
 *
 * <pre>
 *     return Response.html(templates.render("work/show.html", values));
 *     return Response.xml(channel);
 *     return Response.notFound();
 *     return Response.redirect("/works/" + handle);
 * </pre>
 */
public class Response {

    private int status;
    private String contentType;
    private String text;

    /** The bytes to send, for a file response (WEB-4); else null. */
    private File file;

    private Map headers;

    /** Texts by name; a null text is a cookie to be forgotten. */
    private Map cookies;

    /** What a notice says (WEB-5, 3.1); null in any other response. */
    private String title;
    private String sentence;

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
        this.headers = Collections.unmodifiableMap(new HashMap());
        this.cookies = Collections.unmodifiableMap(new HashMap());
    }

    /** Another like this one, with these headers and cookies. */
    private Response(Response like, Map headers, Map cookies) {
        this.status = like.status;
        this.contentType = like.contentType;
        this.text = like.text;
        this.file = like.file;
        this.title = like.title;
        this.sentence = like.sentence;
        this.headers = Collections.unmodifiableMap(headers);
        this.cookies = Collections.unmodifiableMap(cookies);
    }

    /**
     * A notice (WEB-5, 2): the bare page of a title and a sentence,
     * which an application's notice page may set as its own.
     *
     * @param sentence in HTML
     */
    static Response notice(int status, String title, String sentence) {
        Response notice = new Response(status, "text/html",
                                       page(title, sentence));
        notice.title = title;
        notice.sentence = sentence;
        return notice;
    }

    /**
     * This notice set as a page: the same status, headers and
     * cookies with another text.  It is a notice no longer.
     */
    Response set(String page) {
        Response set = new Response(this, headers, cookies);
        set.text = page;
        set.title = null;
        set.sentence = null;
        return set;
    }

    /**
     * This response with a header added, or given another text if
     * it has one of the name.
     */
    public Response withHeader(String name, String value) {
        Map all = new HashMap(headers);
        all.put(name, value);
        return new Response(this, all, cookies);
    }

    /**
     * This response asking the browser besides to keep a cookie:
     * for the whole site, until the browser is closed.
     */
    public Response withCookie(String name, String text) {
        if (text == null) {
            throw new IllegalArgumentException("a cookie needs a text");
        }
        Map all = new HashMap(cookies);
        all.put(name, text);
        return new Response(this, headers, all);
    }

    /** This response asking the browser besides to forget a cookie. */
    public Response withoutCookie(String name) {
        Map all = new HashMap(cookies);
        all.put(name, null);
        return new Response(this, headers, all);
    }

    /** A file response (WEB-4, 3.1). */
    private Response(String contentType, File file) {
        this.status = 200;
        this.contentType = contentType;
        this.file = file;
        this.headers = Collections.unmodifiableMap(new HashMap());
        this.cookies = Collections.unmodifiableMap(new HashMap());
    }

    /**
     * A file, sent as its bytes are (note WEB-4).
     *
     * @exception IllegalArgumentException if the type is missing, or
     *            the file is not there or is not a file
     */
    public static Response file(String contentType, File file) {
        if (contentType == null) {
            throw new IllegalArgumentException(
                    "a response needs a content type");
        }
        if (file == null || !file.isFile()) {
            throw new IllegalArgumentException("there is no file " + file
                                               + " to send");
        }
        return new Response(contentType, file);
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
        return notice(404, "Not Found", "There is nothing at this address.");
    }

    /**
     * Sends the browser to another address, which it will ask for
     * with GET.  A path ("/works/1999.1/0042") is sent as a whole
     * address on the host the browser asked.
     */
    public static Response redirect(String address) {
        StringBuffer link = new StringBuffer(
                "The page you want is <a href=\"");
        Html.escape(address, link);
        link.append("\">here</a>.");
        return notice(302, "Found", link.toString())
                .withHeader("Location", address);
    }

    /** A bare page for when there is no designed one. */
    private static String page(String title, String sentence) {
        return "<html><head><title>" + title + "</title></head>\n"
                + "<body><h1>" + title + "</h1>\n"
                + "<p>" + sentence + "</p></body></html>\n";
    }

    /** Whether the library made this of a title and a sentence. */
    public boolean isNotice() {
        return title != null;
    }

    /** A notice's title; else null. */
    public String getTitle() {
        return title;
    }

    /** A notice's sentence, in HTML; else null. */
    public String getSentence() {
        return sentence;
    }

    public int getStatus() {
        return status;
    }

    public String getContentType() {
        return contentType;
    }

    /** The text to send; null for a file response. */
    public String getText() {
        return text;
    }

    /** The file to send, for a file response; else null. */
    public File getFile() {
        return file;
    }

    /** The headers, text by name; they cannot be changed. */
    public Map getHeaders() {
        return headers;
    }

    /**
     * The cookies, text by name; a name with no text (null) is a
     * cookie the browser is to forget.  They cannot be changed.
     */
    public Map getCookies() {
        return cookies;
    }
}
