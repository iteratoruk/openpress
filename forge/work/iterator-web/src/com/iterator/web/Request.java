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

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * What was asked: a method, a path, parameters, the headers and
 * cookies that came with it, and the identifier the request was
 * given as it arrived.  A request is never changed.
 */
public class Request {

    /** The name of the cookie that carries a session's identifier. */
    static final String SESSION_COOKIE = "session";

    private String identifier;
    private String method;
    private String path;
    private Map parameters;

    /** By name in small letters. */
    private Map headers;

    private Map cookies;

    /** Files sent with a form (WEB-3), by the names of their fields. */
    private Map uploads;

    /** Shared with every request made from this one. */
    private SessionPlace place = new SessionPlace();

    /**
     * A request that came with no headers and no cookies.
     *
     * @param parameters texts by name; null for none
     */
    public Request(String identifier, String method, String path,
                   Map parameters) {
        this(identifier, method, path, parameters, null, null);
    }

    /**
     * @param parameters texts by name; null for none
     * @param headers texts by name, the names in any capitals; null
     *        for none
     * @param cookies texts by name; null for none
     */
    public Request(String identifier, String method, String path,
                   Map parameters, Map headers, Map cookies) {
        this(identifier, method, path, parameters, headers, cookies, null);
    }

    /**
     * @param uploads Uploads by the names of their fields; null for
     *        none.  The request removes none of their files.
     */
    public Request(String identifier, String method, String path,
                   Map parameters, Map headers, Map cookies, Map uploads) {
        this.identifier = identifier;
        this.method = method;
        this.path = path;
        this.parameters = Collections.unmodifiableMap(copy(parameters));
        this.headers = new HashMap();
        if (headers != null) {
            for (Iterator i = headers.entrySet().iterator(); i.hasNext();) {
                Map.Entry header = (Map.Entry) i.next();
                this.headers.put(((String) header.getKey()).toLowerCase(),
                                 header.getValue());
            }
        }
        this.cookies = copy(cookies);
        this.uploads = Collections.unmodifiableMap(copy(uploads));
    }

    private static Map copy(Map given) {
        Map own = new HashMap();
        if (given != null) {
            own.putAll(given);
        }
        return own;
    }

    /**
     * This request with more parameters, each taking the place of
     * one of the same name.
     */
    public Request with(Map more) {
        return with(more, uploads);
    }

    /**
     * This request with more parameters, as with(more), and with
     * these uploads in place of its own: for tests (WEB-3, 6.3).
     */
    public Request with(Map more, Map uploads) {
        Map all = new HashMap(parameters);
        all.putAll(more);
        Request made = new Request(identifier, method, path, all, headers,
                                   cookies, uploads);
        made.place = place;
        return made;
    }

    public String getIdentifier() {
        return identifier;
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    /** The text of a parameter, or null if it was not sent. */
    public String getParameter(String name) {
        return (String) parameters.get(name);
    }

    /** Every parameter, text by name; it cannot be changed. */
    public Map getParameters() {
        return parameters;
    }

    /**
     * The text of a header, by its name in any capitals, or null if
     * it was not sent.
     */
    public String getHeader(String name) {
        return (String) headers.get(name.toLowerCase());
    }

    /** The file sent in that field of a form, or null (WEB-3). */
    public Upload getUpload(String name) {
        return (Upload) uploads.get(name);
    }

    /** Every file sent, by field; it cannot be changed. */
    public Map getUploads() {
        return uploads;
    }

    /** The text of a cookie, or null if it was not sent. */
    public String getCookie(String name) {
        return (String) cookies.get(name);
    }

    /**
     * The session this request belongs to, or null, which is the
     * ordinary case: most requests are from nobody in particular.
     */
    public Session getSession() {
        Session session = place.find(getCookie(SESSION_COOKIE));
        return session == null || session.isEnded() ? null : session;
    }

    /**
     * The session this request belongs to, begun now if there was
     * none.  For an action that has something to remember.  It is
     * kept, and the browser told of it, when the action has
     * returned; the session of a request made by hand is kept in
     * memory and nowhere else.
     */
    public Session beginSession() {
        Session session = getSession();
        if (session == null) {
            session = place.begin();
        }
        return session;
    }

    /**
     * Ends the session this request belongs to, if there is one,
     * and begins another, which holds nothing.  For the moment at
     * which a browser becomes somebody: what it showed before is
     * then worth nothing to anyone who saw it.
     */
    public Session renewSession() {
        return place.renew(getCookie(SESSION_COOKIE));
    }

    /** For the dispatcher: where this request's session is. */
    SessionPlace place() {
        return place;
    }
}
