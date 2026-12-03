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
 * Replies, section 4 of doc/web.txt.
 */
public class ReplyTest extends TestCase {

    public ReplyTest(String name) {
        super(name);
    }

    /** 4.1, 4.2 */
    public void testAPageOfHtml() {
        Reply reply = Reply.html("<p>Hello</p>");
        assertEquals(200, reply.getStatus());
        assertEquals("text/html", reply.getContentType());
        assertEquals("<p>Hello</p>", reply.getText());
    }

    /** 4.2 */
    public void testPlainTextAndXml() {
        assertEquals("text/plain", Reply.text("Hello").getContentType());
        assertEquals("Hello", Reply.text("Hello").getText());
        Reply channel = Reply.xml("<rss version=\"0.91\"/>");
        assertEquals(200, channel.getStatus());
        assertEquals("text/xml", channel.getContentType());
        assertEquals("<rss version=\"0.91\"/>", channel.getText());
    }

    /** 4.2 */
    public void testAnObjectLiteral() {
        Map work = new HashMap();
        work.put("handle", "1999.1/0042");
        Reply reply = Reply.literal(work);
        assertEquals(200, reply.getStatus());
        assertEquals("text/x-object-literal", reply.getContentType());
        assertEquals("{ handle: \"1999.1/0042\" }", reply.getText());
    }

    /** 4.2 */
    public void testNotFound() {
        Reply reply = Reply.notFound();
        assertEquals(404, reply.getStatus());
        assertEquals("text/html", reply.getContentType());
        assert(reply.getText().indexOf("Not Found") >= 0);
    }

    /** 4.2 */
    public void testAnyOtherReplyFromItsParts() {
        Reply reply = new Reply(403, "text/plain", "No.");
        assertEquals(403, reply.getStatus());
        assertEquals("text/plain", reply.getContentType());
        assertEquals("No.", reply.getText());
    }

    /** 4.1: a reply without a type or a text is no reply. */
    public void testAReplyNeedsATypeAndAText() {
        try {
            new Reply(200, null, "text");
            fail("made without a content type");
        } catch (IllegalArgumentException expected) {
        }
        try {
            new Reply(200, "text/plain", null);
            fail("made without a text");
        } catch (IllegalArgumentException expected) {
        }
    }
}
