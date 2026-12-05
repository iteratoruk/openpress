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
import java.io.FileOutputStream;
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

    /** WEB-2, 3.2 */
    public void testAHeaderMakesAnotherResponse() {
        Response plain = Response.html("<p>Hello.</p>");
        Response dated = plain.withHeader("Last-Modified",
                "Mon, 31 Jan 2000 09:00:00 GMT");
        assert(plain.getHeaders().isEmpty());
        assertEquals("Mon, 31 Jan 2000 09:00:00 GMT",
                     dated.getHeaders().get("Last-Modified"));
        assertEquals(200, dated.getStatus());
        assertEquals("text/html", dated.getContentType());
        assertEquals("<p>Hello.</p>", dated.getText());
        try {
            dated.getHeaders().put("X-Other", "x");
            fail("changed the headers of a response");
        } catch (UnsupportedOperationException expected) {
        }
    }

    /** WEB-2, 3.3 */
    public void testACookieToKeepAndACookieToForget() {
        Response plain = Response.html("<p>Hello.</p>");
        Response kept = plain.withCookie("session", "0123abcd");
        assert(plain.getCookies().isEmpty());
        assertEquals("0123abcd", kept.getCookies().get("session"));

        Response forgotten = kept.withoutCookie("session");
        assert(forgotten.getCookies().containsKey("session"));
        assert(forgotten.getCookies().get("session") == null);
        assertEquals("0123abcd", kept.getCookies().get("session"));
    }

    /** WEB-2, 3.2: headers and cookies together. */
    public void testHeadersAndCookiesAreKeptThroughEachOther() {
        Response response = Response.html("x").withHeader("X-One", "1")
                .withCookie("session", "abc").withHeader("X-Two", "2");
        assertEquals("1", response.getHeaders().get("X-One"));
        assertEquals("2", response.getHeaders().get("X-Two"));
        assertEquals("abc", response.getCookies().get("session"));
    }

    /** WEB-2, 3.4 */
    public void testSendingTheReaderElsewhere() {
        Response response = Response.redirect("/works/1999.1/0042?a=1&b=2");
        assertEquals(302, response.getStatus());
        assertEquals("/works/1999.1/0042?a=1&b=2",
                     response.getHeaders().get("Location"));
        assertEquals("text/html", response.getContentType());
        assert(response.getText().indexOf(
                "<a href=\"/works/1999.1/0042?a=1&amp;b=2\">") >= 0);
    }

    private File file(String bytes) throws Exception {
        File file = File.createTempFile("response", ".pdf");
        file.deleteOnExit();
        FileOutputStream out = new FileOutputStream(file);
        out.write(bytes.getBytes("8859_1"));
        out.close();
        return file;
    }

    /** WEB-4, 3.1 */
    public void testAFile() throws Exception {
        File pdf = file("%PDF-1.2");
        Response response = Response.file("application/pdf", pdf);
        assertEquals(200, response.getStatus());
        assertEquals("application/pdf", response.getContentType());
        assertEquals(pdf, response.getFile());
        assert(response.getText() == null);
    }

    /** WEB-4, 3.1: a text is not a file. */
    public void testATextHasNoFile() {
        assert(Response.html("<p>Hello</p>").getFile() == null);
    }

    /** WEB-4, 3.1 */
    public void testAFileMustBeThereAndBeAFile() throws Exception {
        File pdf = file("%PDF-1.2");
        File[] wrong = { new File(pdf.getPath() + ".gone"),
                         new File(pdf.getParent()), null };
        for (int i = 0; i < wrong.length; i++) {
            try {
                Response.file("application/pdf", wrong[i]);
                fail("took " + wrong[i]);
            } catch (IllegalArgumentException e) {
            }
        }
        try {
            Response.file(null, pdf);
            fail("took no type");
        } catch (IllegalArgumentException e) {
        }
    }

    /** WEB-4, 3.4 */
    public void testAFileKeepsItsFileThroughHeadersAndCookies()
            throws Exception {
        File pdf = file("%PDF-1.2");
        Response response = Response.file("application/pdf", pdf)
                .withHeader("Last-Modified", "long ago")
                .withCookie("session", "1")
                .withoutCookie("old");
        assertEquals(pdf, response.getFile());
        assert(response.getText() == null);
        assertEquals("long ago", response.getHeaders().get("Last-Modified"));
    }
}
