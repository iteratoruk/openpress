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

import junit.framework.TestCase;

import com.iterator.commons.log.Destination;
import com.iterator.commons.log.Level;
import com.iterator.commons.log.Log;

/**
 * The servlet, section 7 of doc/web.txt, as far as it can be tried
 * without a servlet engine: what it reads from the engine's request
 * and what it sends.  7.5 is in WiredServletTest.
 */
public class DispatchServletTest extends TestCase {

    /** "cafe" with its accent: four characters, five bytes. */
    private static final String CAFE = "caf" + (char) 233;

    public DispatchServletTest(String name) {
        super(name);
    }

    /** Says what it was asked. */
    private static class Echo implements Action {
        public Response answer(Request request) {
            if ("xml".equals(request.getParameter("as"))) {
                return Response.xml("<said>" + CAFE + "</said>");
            }
            return Response.html(request.getMethod() + " " + request.getPath()
                    + " " + request.getParameter("number")
                    + " " + request.getParameter("page"));
        }
    }

    private static DispatchServlet servlet(long started) {
        Log log = new Log("web", Level.INFO, new Destination[0]);
        Dispatcher dispatcher = new Dispatcher(new Route[] {
            new Route("GET", "/works/:number", new Echo()),
        }, log);
        return new DispatchServlet(dispatcher, started);
    }

    private static FakeResponse asked(DispatchServlet servlet,
                                      FakeRequest request) throws Exception {
        FakeResponse response = new FakeResponse();
        servlet.service(request, response);
        return response;
    }

    private static String text(FakeResponse response) throws Exception {
        return new String(response.bytes(), "UTF8");
    }

    /** 3.2: the path is what follows the place of mounting. */
    public void testThePathAndTheMethod() throws Exception {
        FakeResponse response = asked(servlet(1000),
                new FakeRequest("GET", "", "/works/0042"));
        assertEquals(200, response.status);
        assertEquals("GET /works/0042 0042 null", text(response));
        response = asked(servlet(1000),
                new FakeRequest("GET", "/works", "/0042"));
        assertEquals("GET /works/0042 0042 null", text(response));
        response = asked(servlet(1000),
                new FakeRequest("GET", "/works/0042", null));
        assertEquals("GET /works/0042 0042 null", text(response));
    }

    /** 3.3 */
    public void testTheFirstOfAParameterSentTwice() throws Exception {
        FakeRequest request = new FakeRequest("GET", "", "/works/0042");
        request.send("page", new String[] { "2", "3" });
        assertEquals("GET /works/0042 0042 2",
                     text(asked(servlet(1000), request)));
    }

    /** 4.1 */
    public void testTheStatusIsSent() throws Exception {
        FakeResponse response = asked(servlet(1000),
                new FakeRequest("GET", "", "/journals"));
        assertEquals(404, response.status);
        assert(text(response).indexOf("Not Found") >= 0);
    }

    /** 7.2 */
    public void testTheTextIsSentInUtf8AndSaysSo() throws Exception {
        FakeRequest request = new FakeRequest("GET", "", "/works/0042");
        request.send("as", new String[] { "xml" });
        FakeResponse response = asked(servlet(1000), request);
        assertEquals("text/xml; charset=UTF-8", response.contentType);
        assertEquals("<said>" + CAFE + "</said>", text(response));
        assertEquals(18, response.bytes().length);
        assertEquals(18, response.contentLength);
    }

    /** 7.1, 7.3 */
    public void testEachRequestHasAnIdentifierOfItsOwn() throws Exception {
        DispatchServlet servlet = servlet(1000);
        String first = asked(servlet,
                new FakeRequest("GET", "", "/works/0042")).header("X-Request");
        String second = asked(servlet,
                new FakeRequest("GET", "", "/works/0042")).header("X-Request");
        assertNotNull("no identifier sent", first);
        assert(first.length() > 0);
        assert(first + " twice", !first.equals(second));
    }

    /** 7.1 */
    public void testIdentifiersDifferAcrossARestart() throws Exception {
        String before = asked(servlet(1000),
                new FakeRequest("GET", "", "/works/0042")).header("X-Request");
        String after = asked(servlet(31000),
                new FakeRequest("GET", "", "/works/0042")).header("X-Request");
        assert(before + " twice", !before.equals(after));
    }

    /** 7.4 */
    public void testHeadIsGetWithoutTheText() throws Exception {
        FakeResponse response = asked(servlet(1000),
                new FakeRequest("HEAD", "", "/works/0042"));
        assertEquals(200, response.status);
        assertEquals("text/html; charset=UTF-8", response.contentType);
        assertEquals("GET /works/0042 0042 null".length(),
                     response.contentLength);
        assertEquals(0, response.bytes().length);
    }
}
