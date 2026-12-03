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

import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.commons.log.Destination;
import com.iterator.commons.log.Level;
import com.iterator.commons.log.Log;
import com.iterator.commons.log.LogEntry;
import com.iterator.commons.log.MemoryDestination;

/**
 * Routes and failing actions, sections 5 and 6 of doc/web.txt.
 */
public class DispatcherTest extends TestCase {

    private MemoryDestination written;
    private Log log;

    public DispatcherTest(String name) {
        super(name);
    }

    protected void setUp() {
        written = new MemoryDestination();
        log = new Log("web", Level.INFO, new Destination[] { written });
    }

    /** An action that says which it is and what it was given. */
    private static class Saying implements Action {
        private String name;

        Saying(String name) {
            this.name = name;
        }

        public Response answer(Request request) {
            return Response.text(name + " " + request.getParameter("prefix")
                              + " " + request.getParameter("number")
                              + " " + request.getParameter("page"));
        }
    }

    private static class Failing implements Action {
        public Response answer(Request request) throws Exception {
            throw new Exception("the database is away");
        }
    }

    private static class Silent implements Action {
        public Response answer(Request request) {
            return null;
        }
    }

    private static Request request(String method, String path) {
        return new Request("a1-7", method, path, null);
    }

    private Dispatcher dispatcher() {
        return new Dispatcher(new Route[] {
            new Route("GET", "/works", new Saying("list")),
            new Route("GET", "/works/new", new Saying("form")),
            new Route("GET", "/works/:number", new Saying("short")),
            new Route("GET", "/works/:prefix/:number", new Saying("show")),
            new Route("POST", "/works/:prefix/:number", new Saying("revise")),
            new Route("GET", "/broken", new Failing()),
            new Route("GET", "/silent", new Silent()),
        }, log);
    }

    /** 5.1, 5.3 */
    public void testNamedPartsBecomeParameters() {
        Response response = dispatcher().dispatch(
                request("GET", "/works/1999.1/0042"));
        assertEquals(200, response.getStatus());
        assertEquals("show 1999.1 0042 null", response.getText());
    }

    /** 5.3 */
    public void testANamedPartTakesThePlaceOfAParameterSent() {
        Map sent = new HashMap();
        sent.put("number", "9999");
        sent.put("page", "2");
        Response response = dispatcher().dispatch(
                new Request("a1-7", "GET", "/works/1999.1/0042", sent));
        assertEquals("show 1999.1 0042 2", response.getText());
    }

    /** 5.2 */
    public void testTheSameNumberOfParts() {
        assertEquals("list null null null", dispatcher().dispatch(
                request("GET", "/works")).getText());
        assertEquals(404, dispatcher().dispatch(
                request("GET", "/works/")).getStatus());
        assertEquals(404, dispatcher().dispatch(
                request("GET", "/works/1999.1/0042/files")).getStatus());
        assertEquals(404, dispatcher().dispatch(
                request("GET", "/works/1999.1/")).getStatus());
    }

    /** 5.4 */
    public void testTheFirstRouteThatMatchesAnswers() {
        assertEquals("form null null null", dispatcher().dispatch(
                request("GET", "/works/new")).getText());
        assertEquals("short null 0042 null", dispatcher().dispatch(
                request("GET", "/works/0042")).getText());
    }

    /** 5.4 */
    public void testTheMethodChoosesToo() {
        assertEquals("revise 1999.1 0042 null", dispatcher().dispatch(
                request("POST", "/works/1999.1/0042")).getText());
    }

    /** 5.5 */
    public void testNoSuchPath() {
        Response response = dispatcher().dispatch(request("GET", "/journals"));
        assertEquals(404, response.getStatus());
        assertEquals("text/html", response.getContentType());
    }

    /** 5.5 */
    public void testAPathUnderOtherMethodsOnly() {
        assertEquals(405, dispatcher().dispatch(
                request("POST", "/works")).getStatus());
    }

    /** 5.6 */
    public void testAMistakenPatternIsFoundWhenTheRouteIsMade() {
        try {
            new Route("GET", "works", new Saying("list"));
            fail("made without a stroke at the front");
        } catch (IllegalArgumentException expected) {
            assert(expected.getMessage(),
                   expected.getMessage().indexOf("works") >= 0);
        }
        try {
            new Route("GET", "/works/:", new Saying("list"));
            fail("made with an empty name");
        } catch (IllegalArgumentException expected) {
        }
    }

    /** 6.1 */
    public void testAnActionThatThrows() {
        Response response = dispatcher().dispatch(request("GET", "/broken"));
        assertEquals(500, response.getStatus());
        assertEquals("text/html", response.getContentType());
        assert(response.getText(), response.getText().indexOf("a1-7") >= 0);
        assert(response.getText(), response.getText().indexOf("database") < 0);
    }

    /** 6.2 */
    public void testWhatWasThrownIsLogged() {
        dispatcher().dispatch(request("GET", "/broken"));
        LogEntry entry = error();
        assertNotNull("no error logged", entry);
        assertEquals("a1-7 GET /broken", entry.getMessage());
        assertEquals("the database is away",
                     entry.getThrown().getMessage());
    }

    /** 6.3 */
    public void testAnActionThatReturnsNothingHasFailed() {
        Response response = dispatcher().dispatch(request("GET", "/silent"));
        assertEquals(500, response.getStatus());
        assertNotNull("no error logged", error());
    }

    /** 6.4 */
    public void testEveryRequestAnsweredIsLogged() {
        dispatcher().dispatch(request("GET", "/works/1999.1/0042"));
        dispatcher().dispatch(request("GET", "/journals"));
        LogEntry[] entries = written.getEntries();
        assertEquals(2, entries.length);
        assertEquals(Level.INFO, entries[0].getLevel());
        assertEquals("a1-7 GET /works/1999.1/0042 200",
                     entries[0].getMessage());
        assertEquals("a1-7 GET /journals 404", entries[1].getMessage());
    }

    private LogEntry error() {
        LogEntry[] entries = written.getEntries();
        for (int i = 0; i < entries.length; i++) {
            if (entries[i].getLevel() == Level.ERROR) {
                return entries[i];
            }
        }
        return null;
    }
}
