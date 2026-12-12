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
import com.iterator.commons.log.LogEntry;
import com.iterator.commons.log.MemoryDestination;

/** The pages the library makes itself (note WEB-5). */
public class NoticeTest extends TestCase {

    private MemoryDestination written;
    private Log log;

    public NoticeTest(String name) {
        super(name);
    }

    protected void setUp() {
        written = new MemoryDestination();
        log = new Log("web", Level.INFO, new Destination[] { written });
    }

    /** A notice page that only says what it was given. */
    private static class Framed implements NoticePage {
        public String page(int status, String title, String sentence) {
            return "[" + status + "|" + title + "|" + sentence + "]";
        }
    }

    private static class Broken implements NoticePage {
        public String page(int status, String title, String sentence)
                throws Exception {
            throw new Exception("the template is away");
        }
    }

    private static class Mute implements NoticePage {
        public String page(int status, String title, String sentence) {
            return null;
        }
    }

    /** An action that answers with what it was made with. */
    private static class Giving implements Action {
        private Response response;

        Giving(Response response) {
            this.response = response;
        }

        public Response answer(Request request) {
            return response;
        }
    }

    private static class Failing implements Action {
        public Response answer(Request request) throws Exception {
            throw new Exception("the database is away");
        }
    }

    private static Request request(String method, String path) {
        return new Request("a1-7", method, path, null);
    }

    private Dispatcher dispatcher(NoticePage noticePage) {
        return new Dispatcher(new Route[] {
            new Route("GET", "/hidden", new Giving(Response.notFound())),
            new Route("GET", "/moved", new Giving(
                    Response.redirect("/works?a=1&b=2")
                            .withCookie("seen", "yes"))),
            new Route("GET", "/page", new Giving(Response.html("<p>Own</p>"))),
            new Route("GET", "/gone", new Giving(
                    new Response(404, "text/html", "<p>Our own words</p>"))),
            new Route("GET", "/broken", new Failing()),
        }, log, null, noticePage);
    }

    private Response asked(String method, String path) {
        return dispatcher(new Framed()).dispatch(request(method, path));
    }

    /** 3.1, 3.3 */
    public void testWhatTheLibraryMakesOfATitleAndASentenceIsANotice() {
        Response missing = Response.notFound();
        assert(missing.isNotice());
        assertEquals("Not Found", missing.getTitle());
        assertEquals("There is nothing at this address.",
                     missing.getSentence());
        Response own = new Response(404, "text/html", "<p>Our own</p>");
        assert(!own.isNotice());
        assert(own.getTitle() == null && own.getSentence() == null);
        assert(!Response.html("<p>A page</p>").isNotice());
    }

    /** 3.1, 3.2 */
    public void testARedirectionIsANoticeAndStaysOne() {
        Response moved = Response.redirect("/works?a=1&b=2")
                .withCookie("seen", "yes").withHeader("X-More", "so");
        assert(moved.isNotice());
        assertEquals("Found", moved.getTitle());
        assertEquals("The page you want is <a href=\"/works?a=1&amp;b=2\">"
                     + "here</a>.", moved.getSentence());
    }

    /** 4.2 */
    public void testTheNoticesTheDispatcherMakesAreSetByTheApplication() {
        Response missing = asked("GET", "/nowhere");
        assertEquals(404, missing.getStatus());
        assertEquals("text/html", missing.getContentType());
        assertEquals("[404|Not Found|There is nothing at this address.]",
                     missing.getText());
        Response refused = asked("POST", "/page");
        assertEquals(405, refused.getStatus());
        assertEquals("[405|Method Not Allowed|This address does not take"
                     + " that kind of request.]", refused.getText());
        Response failed = asked("GET", "/broken");
        assertEquals(500, failed.getStatus());
        assert(failed.getText(), failed.getText().startsWith(
                "[500|Something Went Wrong|The fault is ours"));
        assert(failed.getText(), failed.getText().indexOf("a1-7") > 0);
    }

    /** 4.2 */
    public void testANoticeAnActionReturnsIsSetToo() {
        Response hidden = asked("GET", "/hidden");
        assertEquals(404, hidden.getStatus());
        assertEquals("[404|Not Found|There is nothing at this address.]",
                     hidden.getText());
        Response moved = asked("GET", "/moved");
        assertEquals(302, moved.getStatus());
        assertEquals("/works?a=1&b=2", moved.getHeaders().get("Location"));
        assertEquals("yes", moved.getCookies().get("seen"));
        assertEquals("[302|Found|The page you want is <a href=\"/works?a=1"
                     + "&amp;b=2\">here</a>.]", moved.getText());
    }

    /** 4.2 */
    public void testABodyRefusedIsSetToo() {
        Dispatcher dispatcher = dispatcher(new Framed());
        Response tooLong = dispatcher.refused(request("POST", "/page"),
                new RefusedBody(413, "a body of 20000000 bytes"));
        assertEquals(413, tooLong.getStatus());
        assert(tooLong.getText(), tooLong.getText().startsWith(
                "[413|Too Much Was Sent|"));
        Response unread = dispatcher.refused(request("POST", "/page"),
                new RefusedBody(400, "no boundary is named"));
        assertEquals(400, unread.getStatus());
        assert(unread.getText(), unread.getText().startsWith(
                "[400|Bad Request|"));
    }

    /** 4.3 */
    public void testWhatAnActionMadeItselfIsLeftAlone() {
        assertEquals("<p>Own</p>", asked("GET", "/page").getText());
        Response gone = asked("GET", "/gone");
        assertEquals(404, gone.getStatus());
        assertEquals("<p>Our own words</p>", gone.getText());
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

    /** 4.4 */
    public void testANoticePageThatFailsDoesNotCostTheAnswer() {
        Response missing = dispatcher(new Broken()).dispatch(
                request("GET", "/nowhere"));
        assertEquals(404, missing.getStatus());
        assertEquals(Response.notFound().getText(), missing.getText());
        assertNotNull("no error logged", error());
        assertEquals("the template is away",
                     error().getThrown().getMessage());
        Response mute = dispatcher(new Mute()).dispatch(
                request("GET", "/nowhere"));
        assertEquals(Response.notFound().getText(), mute.getText());
    }

    /** 4.5 */
    public void testWithoutANoticePageTheBarePagesAreSent() {
        Response missing = dispatcher(null).dispatch(
                request("GET", "/nowhere"));
        assertEquals(Response.notFound().getText(), missing.getText());
        assert(missing.getText().indexOf("<h1>Not Found</h1>") > 0);
    }
}
