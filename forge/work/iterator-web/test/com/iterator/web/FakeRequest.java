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

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.Principal;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Locale;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletInputStream;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

/**
 * As much of the engine's request as the servlet looks at; the rest
 * says nothing.
 */
class FakeRequest implements HttpServletRequest {

    String method = "GET";
    String servletPath = "";
    String pathInfo;
    Hashtable parameters = new Hashtable();

    /** As sent: names with their capitals. */
    Hashtable headers = new Hashtable();

    /** Null for none, as the engine has it. */
    Cookie[] cookies;

    /** What follows the headers, of this type; null for none. */
    String contentType;
    byte[] body;

    /** Whether the length of the body is said beforehand. */
    boolean lengthSaid = true;

    /** Whether anything read the body. */
    boolean bodyRead;

    FakeRequest(String method, String servletPath, String pathInfo) {
        this.method = method;
        this.servletPath = servletPath;
        this.pathInfo = pathInfo;
    }

    void send(String name, String[] texts) {
        parameters.put(name, texts);
    }

    public String getMethod() {
        return method;
    }

    public String getServletPath() {
        return servletPath;
    }

    public String getPathInfo() {
        return pathInfo;
    }

    public String getParameter(String name) {
        String[] texts = (String[]) parameters.get(name);
        return texts == null ? null : texts[0];
    }

    public Enumeration getParameterNames() {
        return parameters.keys();
    }

    public String[] getParameterValues(String name) {
        return (String[]) parameters.get(name);
    }

    public Cookie[] getCookies() {
        return cookies;
    }

    public String getHeader(String name) {
        for (Enumeration names = headers.keys(); names.hasMoreElements();) {
            String sent = (String) names.nextElement();
            if (sent.equalsIgnoreCase(name)) {
                return (String) headers.get(sent);
            }
        }
        return null;
    }

    public Enumeration getHeaderNames() {
        return headers.keys();
    }

    // Nothing below is looked at.

    public String getAuthType() { return null; }
    public long getDateHeader(String name) { return -1; }
    public Enumeration getHeaders(String name) { return null; }
    public int getIntHeader(String name) { return -1; }
    public String getPathTranslated() { return null; }
    public String getContextPath() { return ""; }
    public String getQueryString() { return null; }
    public String getRemoteUser() { return null; }
    public boolean isUserInRole(String role) { return false; }
    public Principal getUserPrincipal() { return null; }
    public String getRequestedSessionId() { return null; }
    public String getRequestURI() { return null; }
    public HttpSession getSession(boolean create) { return null; }
    public HttpSession getSession() { return null; }
    public boolean isRequestedSessionIdValid() { return false; }
    public boolean isRequestedSessionIdFromCookie() { return false; }
    public boolean isRequestedSessionIdFromURL() { return false; }
    public boolean isRequestedSessionIdFromUrl() { return false; }
    public Object getAttribute(String name) { return null; }
    public Enumeration getAttributeNames() { return null; }
    public String getCharacterEncoding() { return null; }
    public int getContentLength() {
        return body == null || !lengthSaid ? -1 : body.length;
    }

    public String getContentType() { return contentType; }

    public ServletInputStream getInputStream() {
        final ByteArrayInputStream in = new ByteArrayInputStream(
                body == null ? new byte[0] : body);
        return new ServletInputStream() {
            public int read() throws IOException {
                bodyRead = true;
                return in.read();
            }

            public int read(byte[] into, int from, int most)
                    throws IOException {
                bodyRead = true;
                return in.read(into, from, most);
            }
        };
    }
    public String getProtocol() { return "HTTP/1.0"; }
    public String getScheme() { return "http"; }
    public String getServerName() { return "localhost"; }
    public int getServerPort() { return 80; }
    public BufferedReader getReader() { return null; }
    public String getRemoteAddr() { return "127.0.0.1"; }
    public String getRemoteHost() { return "localhost"; }
    public void setAttribute(String name, Object value) { }
    public void removeAttribute(String name) { }
    public Locale getLocale() { return null; }
    public Enumeration getLocales() { return null; }
    public boolean isSecure() { return false; }
    public RequestDispatcher getRequestDispatcher(String path) { return null; }
    public String getRealPath(String path) { return null; }
}
