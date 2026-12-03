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
import java.io.IOException;
import java.io.OutputStream;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.UnavailableException;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.iterator.container.Container;
import com.iterator.container.WiringException;

/**
 * The one servlet of an application.  It makes a request of what
 * the engine gives it, has the dispatcher find the response, and sends
 * the response.  Nothing else in the program touches the servlet
 * interface.
 *
 * <p>In web.xml it is told the file of the wiring, and the engine
 * is told to give it every request:
 *
 * <pre>
 *     &lt;servlet&gt;
 *       &lt;servlet-name&gt;dispatch&lt;/servlet-name&gt;
 *       &lt;servlet-class&gt;com.iterator.web.DispatchServlet&lt;/servlet-class&gt;
 *       &lt;init-param&gt;
 *         &lt;param-name&gt;wiring&lt;/param-name&gt;
 *         &lt;param-value&gt;/etc/openpress/web&lt;/param-value&gt;
 *       &lt;/init-param&gt;
 *     &lt;/servlet&gt;
 * </pre>
 *
 * The components of the wiring are made and started when the
 * engine initialises the servlet and stopped when it destroys it.
 */
public class DispatchServlet extends HttpServlet {

    private Dispatcher dispatcher;

    /** The components, when they came from a wiring. */
    private Container container;

    /** The first half of every identifier: when we started. */
    private String started;

    private long count = 0;

    /** For the servlet engine. */
    public DispatchServlet() {
        this(null, System.currentTimeMillis());
    }

    /**
     * @param started the time of starting, in milliseconds; no two
     *        servlets of one application may be given the same
     */
    DispatchServlet(Dispatcher dispatcher, long started) {
        this.dispatcher = dispatcher;
        this.started = Long.toString(started, 36);
    }

    /**
     * Makes and starts the components of the wiring.
     *
     * @exception UnavailableException if that cannot be done; the
     *            message says why
     */
    public void init() throws ServletException {
        String file = getInitParameter("wiring");
        if (file == null) {
            throw new UnavailableException("the servlet has not been told"
                    + " its wiring (the parameter \"wiring\")");
        }
        String name = getInitParameter("dispatcher");
        if (name == null) {
            name = "dispatcher";
        }
        try {
            Container made = Container.read(new File(file));
            Object found;
            try {
                found = made.get(name);
            } catch (IllegalArgumentException e) {
                throw new WiringException(file + ": " + e.getMessage()
                        + " to be the dispatcher");
            }
            if (!(found instanceof Dispatcher)) {
                throw new WiringException(file + ": the component " + name
                        + " is not a dispatcher");
            }
            made.start();
            container = made;
            dispatcher = (Dispatcher) found;
        } catch (WiringException e) {
            throw new UnavailableException(e.getMessage());
        }
    }

    /** Stops the components. */
    public void destroy() {
        if (container != null) {
            container.stop();
            container = null;
        }
    }

    protected void service(HttpServletRequest asked,
                           HttpServletResponse sending)
            throws IOException {
        boolean head = asked.getMethod().equals("HEAD");
        Request request = new Request(identifier(),
                head ? "GET" : asked.getMethod(), path(asked),
                parameters(asked), headers(asked), cookies(asked));
        Response response = dispatcher.dispatch(request);

        byte[] text = response.getText().getBytes("UTF8");
        sending.setStatus(response.getStatus());
        sending.setContentType(response.getContentType()
                               + "; charset=UTF-8");
        sending.setContentLength(text.length);
        for (Iterator i = response.getHeaders().entrySet().iterator();
                i.hasNext();) {
            Map.Entry header = (Map.Entry) i.next();
            String value = (String) header.getValue();
            if (header.getKey().equals("Location")) {
                value = wholeAddress(value, asked);
            }
            sending.setHeader((String) header.getKey(), value);
        }
        for (Iterator i = response.getCookies().entrySet().iterator();
                i.hasNext();) {
            Map.Entry named = (Map.Entry) i.next();
            String kept = (String) named.getValue();
            Cookie cookie = new Cookie((String) named.getKey(),
                                       kept == null ? "" : kept);
            cookie.setPath("/");
            // Below nought: until the browser is closed.  Nought:
            // forget it now.
            cookie.setMaxAge(kept == null ? 0 : -1);
            sending.addCookie(cookie);
        }
        sending.setHeader("X-Request", request.getIdentifier());
        if (!head) {
            OutputStream out = sending.getOutputStream();
            out.write(text);
            out.flush();
        }
    }

    /**
     * A path to send the browser to, as a whole address on the host
     * the browser asked: HTTP wants a whole address in "Location",
     * and only the browser knows by what name and port it reached
     * us.  Anything else is left as it is.
     */
    private static String wholeAddress(String address,
                                       HttpServletRequest asked) {
        String host = asked.getHeader("Host");
        if (!address.startsWith("/") || host == null) {
            return address;
        }
        return asked.getScheme() + "://" + host + address;
    }

    private synchronized String identifier() {
        count++;
        return started + "-" + Long.toString(count, 36);
    }

    private static String path(HttpServletRequest asked) {
        String path = asked.getServletPath();
        if (asked.getPathInfo() != null) {
            path = path + asked.getPathInfo();
        }
        return path;
    }

    private static Map parameters(HttpServletRequest asked) {
        Map parameters = new HashMap();
        for (Enumeration names = asked.getParameterNames();
                names.hasMoreElements();) {
            String name = (String) names.nextElement();
            parameters.put(name, asked.getParameter(name));
        }
        return parameters;
    }

    private static Map headers(HttpServletRequest asked) {
        Map headers = new HashMap();
        Enumeration names = asked.getHeaderNames();
        while (names != null && names.hasMoreElements()) {
            String name = (String) names.nextElement();
            headers.put(name, asked.getHeader(name));
        }
        return headers;
    }

    private static Map cookies(HttpServletRequest asked) {
        Map cookies = new HashMap();
        Cookie[] sent = asked.getCookies();
        for (int i = 0; sent != null && i < sent.length; i++) {
            // The first of a name is the one for the nearest path.
            if (!cookies.containsKey(sent[i].getName())) {
                cookies.put(sent[i].getName(), sent[i].getValue());
            }
        }
        return cookies;
    }
}
