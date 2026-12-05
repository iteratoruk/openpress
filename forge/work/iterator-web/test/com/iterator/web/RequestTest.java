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
import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

/**
 * Requests, section 3 of doc/web.txt.
 */
public class RequestTest extends TestCase {

    public RequestTest(String name) {
        super(name);
    }

    /** 3.4 */
    public void testMadeByHand() {
        Map sent = new HashMap();
        sent.put("page", "2");
        Request request = new Request("a1-7", "GET", "/works", sent);
        assertEquals("a1-7", request.getIdentifier());
        assertEquals("GET", request.getMethod());
        assertEquals("/works", request.getPath());
        assertEquals("2", request.getParameter("page"));
    }

    /** 3.3 */
    public void testAParameterNotSentIsAbsent() {
        Request request = new Request("a1-7", "GET", "/works", null);
        assert(request.getParameter("page") == null);
        assertEquals(0, request.getParameters().size());
    }

    /** 3.4: what the request was made from may change afterwards. */
    public void testKeepsItsOwnParameters() {
        Map sent = new HashMap();
        sent.put("page", "2");
        Request request = new Request("a1-7", "GET", "/works", sent);
        sent.put("page", "3");
        assertEquals("2", request.getParameter("page"));
        try {
            request.getParameters().put("page", "4");
            fail("changed");
        } catch (UnsupportedOperationException expected) {
        }
    }

    /** 5.3 */
    public void testWithMoreParameters() {
        Map sent = new HashMap();
        sent.put("page", "2");
        sent.put("number", "sent");
        Request request = new Request("a1-7", "GET", "/works/0042", sent);
        Map named = new HashMap();
        named.put("number", "0042");
        Request given = request.with(named);
        assertEquals("0042", given.getParameter("number"));
        assertEquals("2", given.getParameter("page"));
        assertEquals("a1-7", given.getIdentifier());
        assertEquals("GET", given.getMethod());
        assertEquals("/works/0042", given.getPath());
        assertEquals("sent", request.getParameter("number"));
    }

    private static Request withHeadersAndCookies() {
        Map headers = new HashMap();
        headers.put("Host", "www.openpress.org");
        headers.put("User-Agent", "Mozilla/4.7");
        Map cookies = new HashMap();
        cookies.put("session", "0123abcd");
        return new Request("r1", "GET", "/works", null, headers, cookies);
    }

    /** WEB-2, 3.1 */
    public void testHeadersByNameWhateverTheCapitals() {
        Request request = withHeadersAndCookies();
        assertEquals("www.openpress.org", request.getHeader("Host"));
        assertEquals("www.openpress.org", request.getHeader("host"));
        assertEquals("Mozilla/4.7", request.getHeader("USER-AGENT"));
        assert(request.getHeader("Referer") == null);
    }

    /** WEB-2, 3.1 */
    public void testCookiesByName() {
        Request request = withHeadersAndCookies();
        assertEquals("0123abcd", request.getCookie("session"));
        assert(request.getCookie("Session") == null);
        assert(request.getCookie("other") == null);
    }

    /** WEB-2, 3.1: a request made the old way was sent neither. */
    public void testARequestWithoutHeadersOrCookies() {
        Request request = new Request("r1", "GET", "/works", null);
        assert(request.getHeader("Host") == null);
        assert(request.getCookie("session") == null);
    }

    /** WEB-2, 3.1; WEB-1, 5.3 */
    public void testHeadersAndCookiesStayWhenParametersAreAdded() {
        Map more = new HashMap();
        more.put("number", "0042");
        Request request = withHeadersAndCookies().with(more);
        assertEquals("www.openpress.org", request.getHeader("host"));
        assertEquals("0123abcd", request.getCookie("session"));
    }

    /** WEB-3, 6.2, 6.3 */
    public void testUploadsGivenInATest() {
        Map uploads = new HashMap();
        Upload paper = new Upload("paper", "manias.tex", "application/x-tex",
                                  42, new File("/tmp/nothing"));
        uploads.put("paper", paper);
        Request request = new Request("1", "POST", "/send", null, null, null,
                                      uploads);
        assert(request.getUpload("paper") == paper);
        assertEquals(null, request.getUpload("figure"));
        assertEquals(1, request.getUploads().size());
        Map more = new HashMap();
        more.put("number", "0042");
        assert(request.with(more).getUpload("paper") == paper);
        assertEquals(0, new Request("2", "GET", "/", null).getUploads().size());
    }

    /** WEB-3, 6.3: with() giving uploads, the session shared. */
    public void testWithMoreParametersAndUploads() {
        Request browser = new Request("1", "POST", "/", null);
        Session session = browser.beginSession();
        Map uploads = new HashMap();
        Upload paper = new Upload("paper", "manias.tex", null, 1,
                                  new File("/tmp/nothing"));
        uploads.put("paper", paper);
        Map more = new HashMap();
        more.put("title", "On Manias");
        Request sending = browser.with(more, uploads);
        assert(sending.getUpload("paper") == paper);
        assertEquals("On Manias", sending.getParameter("title"));
        assert(sending.getSession() == session);
        assertEquals(0, browser.getUploads().size());
    }
}
