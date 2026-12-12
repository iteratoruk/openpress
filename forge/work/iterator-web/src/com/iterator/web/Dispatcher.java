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

import com.iterator.commons.log.Log;

/**
 * The table that says which action answers a request for which
 * path, and the finding of the action in it.  In a wiring:
 *
 * <pre>
 *     dispatcher: { class: "com.iterator.web.Dispatcher",
 *                   args: [[{ class: "com.iterator.web.Route",
 *                             args: ["GET", "/works/:prefix/:number",
 *                                    { ref: "showWork" }] }],
 *                          { ref: "log" }] }
 * </pre>
 */
public class Dispatcher {

    private Route[] routes;
    private Log log;

    /** Null when the application keeps none. */
    private Sessions sessions;

    /** Null when the library's own pages are sent bare. */
    private NoticePage noticePage;

    /**
     * A dispatcher of an application that keeps no sessions: an
     * action that begins one has failed.
     *
     * @param routes the table; they are tried in this order
     */
    public Dispatcher(Route[] routes, Log log) {
        this(routes, log, null);
    }

    /**
     * @param sessions where sessions are kept
     */
    public Dispatcher(Route[] routes, Log log, Sessions sessions) {
        this(routes, log, sessions, null);
    }

    /**
     * @param noticePage how the application sets the library's own
     *        pages (note WEB-5); null for the bare ones
     */
    public Dispatcher(Route[] routes, Log log, Sessions sessions,
                      NoticePage noticePage) {
        this.routes = routes;
        this.log = log;
        this.sessions = sessions;
        this.noticePage = noticePage;
    }

    /**
     * Has the request answered.  There is always a response: when no
     * route matches, and when the action fails, the response says so.
     */
    public Response dispatch(Request request) {
        Response response = set(request, answer(request));
        log.info(said(request) + " " + response.getStatus());
        return response;
    }

    /**
     * Answers a request whose body was refused (WEB-3, 5), asking no
     * action.
     */
    Response refused(Request request, RefusedBody refusal) {
        Response response;
        if (refusal.getStatus() == 413) {
            response = Response.notice(413, "Too Much Was Sent",
                    "What was sent is more than this address will take.");
        } else {
            response = Response.notice(refusal.getStatus(), "Bad Request",
                    "What was sent could not be read.  If you were"
                    + " sending a file, please send it again.");
        }
        response = set(request, response);
        log.info(said(request) + " " + response.getStatus() + " "
                 + refusal.getMessage());
        return response;
    }

    /**
     * A notice set as the application's own page, if it has a notice
     * page; any other response as it is (WEB-5, 4.2 to 4.5).
     */
    private Response set(Request request, Response response) {
        if (noticePage == null || !response.isNotice()) {
            return response;
        }
        try {
            String page = noticePage.page(response.getStatus(),
                    response.getTitle(), response.getSentence());
            if (page == null) {
                throw new IllegalStateException(
                        noticePage.getClass().getName() + " gave no page");
            }
            return response.set(page);
        } catch (Throwable thrown) {
            if (thrown instanceof ThreadDeath) {
                throw (ThreadDeath) thrown;
            }
            log.error(said(request), thrown);
            return response;
        }
    }

    private Response answer(Request request) {
        boolean pathKnown = false;
        for (int i = 0; i < routes.length; i++) {
            Map named = routes[i].match(request.getPath());
            if (named == null) {
                continue;
            }
            pathKnown = true;
            if (routes[i].getMethod().equals(request.getMethod())) {
                return answer(routes[i].getAction(), request.with(named));
            }
        }
        if (pathKnown) {
            return Response.notice(405, "Method Not Allowed",
                    "This address does not take that kind of request.");
        }
        return Response.notFound();
    }

    private Response answer(Action action, Request request) {
        try {
            request.place().keptIn(sessions);
            Response response = action.answer(request);
            if (response == null) {
                throw new IllegalStateException(
                        action.getClass().getName() + " returned no response");
            }
            for (int i = 0; i < request.place().left().size(); i++) {
                Session left = (Session) request.place().left().get(i);
                // One begun in this very request was never stored.
                if (!left.isNew()) {
                    sessions.store(left);
                }
            }
            return settled(request.place().used(), response);
        } catch (Throwable thrown) {
            if (thrown instanceof ThreadDeath) {
                throw (ThreadDeath) thrown;
            }
            log.error(said(request), thrown);
            return Response.notice(500, "Something Went Wrong",
                    "The fault is ours and has been recorded.  If you"
                    + " write to us about it, please quote "
                    + request.getIdentifier() + ".");
        }
    }

    /**
     * Keeps what the action did to the session, if it did anything,
     * and tells the browser what it must know of it.
     *
     * @param session the session the action had; null for none
     */
    private Response settled(Session session, Response response) {
        if (session == null) {
            return response;
        }
        if (session.isEnded()) {
            if (session.isNew()) {
                return response;
            }
            sessions.store(session);
            return response.withoutCookie(Request.SESSION_COOKIE);
        }
        if (session.isNew()) {
            if (sessions == null) {
                throw new IllegalStateException("a session was begun, and"
                        + " the dispatcher has been given no sessions to"
                        + " keep it in");
            }
            sessions.store(session);
            return response.withCookie(Request.SESSION_COOKIE,
                                       session.getIdentifier());
        }
        if (session.isChanged()) {
            sessions.store(session);
        }
        return response;
    }

    private static String said(Request request) {
        return request.getIdentifier() + " " + request.getMethod() + " "
                + request.getPath();
    }
}
