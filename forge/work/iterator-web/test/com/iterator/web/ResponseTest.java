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

/**
 * Responses, section 4 of doc/web.txt.
 */
public class ResponseTest extends TestCase {

    public ResponseTest(String name) {
        super(name);
    }

    /** 4.1, 4.2 */
    public void testAPageOfHtml() {
        Response response = Response.html("<p>Hello</p>");
        assertEquals(200, response.getStatus());
        assertEquals("text/html", response.getContentType());
        assertEquals("<p>Hello</p>", response.getText());
    }

    /** 4.2 */
    public void testPlainTextAndXml() {
        assertEquals("text/plain", Response.text("Hello").getContentType());
        assertEquals("Hello", Response.text("Hello").getText());
        Response channel = Response.xml("<rss version=\"0.91\"/>");
        assertEquals(200, channel.getStatus());
        assertEquals("text/xml", channel.getContentType());
        assertEquals("<rss version=\"0.91\"/>", channel.getText());
    }

    /** 4.2 */
    public void testAnObjectLiteral() {
        Map work = new HashMap();
        work.put("handle", "1999.1/0042");
        Response response = Response.literal(work);
        assertEquals(200, response.getStatus());
        assertEquals("text/x-object-literal", response.getContentType());
        assertEquals("{ handle: \"1999.1/0042\" }", response.getText());
    }

    /** 4.2 */
    public void testNotFound() {
        Response response = Response.notFound();
        assertEquals(404, response.getStatus());
        assertEquals("text/html", response.getContentType());
        assert(response.getText().indexOf("Not Found") >= 0);
    }

    /** 4.2 */
    public void testAnyOtherResponseFromItsParts() {
        Response response = new Response(403, "text/plain", "No.");
        assertEquals(403, response.getStatus());
        assertEquals("text/plain", response.getContentType());
        assertEquals("No.", response.getText());
    }

    /** 4.1: a response without a type or a text is no response. */
    public void testAResponseNeedsATypeAndAText() {
        try {
            new Response(200, null, "text");
            fail("made without a content type");
        } catch (IllegalArgumentException expected) {
        }
        try {
            new Response(200, "text/plain", null);
            fail("made without a text");
        } catch (IllegalArgumentException expected) {
        }
    }
}
