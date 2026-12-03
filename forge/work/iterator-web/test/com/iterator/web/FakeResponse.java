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

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletResponse;

/**
 * Keeps what the servlet sends so that a test can look at it.
 */
class FakeResponse implements HttpServletResponse {

    int status = 200;
    String contentType;
    int contentLength = -1;
    Map headers = new HashMap();
    List cookies = new ArrayList();
    ByteArrayOutputStream sent = new ByteArrayOutputStream();

    byte[] bytes() {
        return sent.toByteArray();
    }

    String header(String name) {
        return (String) headers.get(name);
    }

    Cookie cookie(String name) {
        for (int i = 0; i < cookies.size(); i++) {
            Cookie cookie = (Cookie) cookies.get(i);
            if (cookie.getName().equals(name)) {
                return cookie;
            }
        }
        return null;
    }

    public void addCookie(Cookie cookie) {
        cookies.add(cookie);
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public void setContentType(String type) {
        this.contentType = type;
    }

    public void setContentLength(int length) {
        this.contentLength = length;
    }

    public void setHeader(String name, String value) {
        headers.put(name, value);
    }

    public ServletOutputStream getOutputStream() {
        return new ServletOutputStream() {
            public void write(int b) {
                sent.write(b);
            }
        };
    }

    // Nothing below is used.

    private static UnsupportedOperationException unused() {
        return new UnsupportedOperationException("not in the fake");
    }

    public boolean containsHeader(String name) { throw unused(); }
    public String encodeURL(String url) { throw unused(); }
    public String encodeRedirectURL(String url) { throw unused(); }
    public String encodeUrl(String url) { throw unused(); }
    public String encodeRedirectUrl(String url) { throw unused(); }
    public void sendError(int status, String message) { throw unused(); }
    public void sendError(int status) { throw unused(); }
    public void sendRedirect(String location) { throw unused(); }
    public void setDateHeader(String name, long date) { throw unused(); }
    public void addDateHeader(String name, long date) { throw unused(); }
    public void addHeader(String name, String value) { throw unused(); }
    public void setIntHeader(String name, int value) { throw unused(); }
    public void addIntHeader(String name, int value) { throw unused(); }
    public void setStatus(int status, String message) { throw unused(); }
    public String getCharacterEncoding() { throw unused(); }
    public PrintWriter getWriter() { throw unused(); }
    public void setBufferSize(int size) { throw unused(); }
    public int getBufferSize() { throw unused(); }
    public void flushBuffer() { throw unused(); }
    public boolean isCommitted() { throw unused(); }
    public void reset() { throw unused(); }
    public void setLocale(Locale locale) { throw unused(); }
    public Locale getLocale() { throw unused(); }
}
