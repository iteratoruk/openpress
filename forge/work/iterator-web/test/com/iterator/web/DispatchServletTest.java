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
import java.io.File;
import java.io.FileInputStream;

import javax.servlet.http.Cookie;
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

    /** 3.3: what was typed, not the bytes it was sent as. */
    public void testAParameterIsReadAsUtf8() throws Exception {
        String typed = "\u0141ukasiewicz \u2014 " + CAFE;
        FakeRequest request = new FakeRequest("GET", "", "/works/0042");
        request.send("page", new String[] {
            new String(typed.getBytes("UTF8"), "8859_1") });
        assertEquals("GET /works/0042 0042 " + typed,
                     text(asked(servlet(1000), request)));
    }

    /** 3.3: an engine that read the characters itself is believed. */
    public void testAParameterReadAlreadyIsLeftAlone() throws Exception {
        String typed = "\u0141ukasiewicz \u2014 " + CAFE;
        FakeRequest request = new FakeRequest("GET", "", "/works/0042");
        request.send("page", new String[] { typed });
        assertEquals("GET /works/0042 0042 " + typed,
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

    /** Says what came with the request, and answers with extras. */
    private static class Extras implements Action {
        public Response answer(Request request) {
            if ("/go".equals(request.getPath())) {
                return Response.redirect(request.getParameter("to"));
            }
            return Response.text(request.getHeader("user-agent") + " "
                            + request.getCookie("session") + " "
                            + request.getCookie("other"))
                    .withHeader("Last-Modified", "long ago")
                    .withCookie("session", "new1")
                    .withoutCookie("old");
        }
    }

    private static DispatchServlet extras() {
        Log log = new Log("web", Level.INFO, new Destination[0]);
        return new DispatchServlet(new Dispatcher(new Route[] {
            new Route("GET", "/extras", new Extras()),
            new Route("POST", "/go", new Extras()),
        }, log), 1);
    }

    /** WEB-2, 3.1 */
    public void testHeadersAndCookiesReachTheAction() throws Exception {
        FakeRequest request = new FakeRequest("GET", "", "/extras");
        request.headers.put("User-Agent", "Mozilla/4.7");
        request.cookies = new Cookie[] {
            new Cookie("session", "abc"), new Cookie("colour", "red"),
        };
        assertEquals("Mozilla/4.7 abc null",
                     text(asked(extras(), request)));
    }

    /** WEB-2, 3.1: the engine gives null for no cookies at all. */
    public void testNoCookiesAtAll() throws Exception {
        FakeRequest request = new FakeRequest("GET", "", "/extras");
        assertEquals("null null null", text(asked(extras(), request)));
    }

    /** WEB-2, 3.2, 3.3 */
    public void testHeadersAndCookiesOfTheResponseAreSent()
            throws Exception {
        FakeResponse response = asked(extras(),
                new FakeRequest("GET", "", "/extras"));
        assertEquals("long ago", response.header("Last-Modified"));
        assertNotNull("X-Request", response.header("X-Request"));
        assertEquals(2, response.cookies.size());

        Cookie kept = response.cookie("session");
        assertEquals("new1", kept.getValue());
        assertEquals("/", kept.getPath());
        assert("until the browser is closed", kept.getMaxAge() < 0);

        Cookie forgotten = response.cookie("old");
        assertEquals("/", forgotten.getPath());
        assertEquals(0, forgotten.getMaxAge());
    }

    /** WEB-2, 3.5 */
    public void testAPathToGoToIsSentAsAWholeAddress() throws Exception {
        FakeRequest request = new FakeRequest("POST", "", "/go");
        request.send("to", new String[] {"/works/1999.1/0042"});
        request.headers.put("Host", "127.0.0.1:8080");
        FakeResponse response = asked(extras(), request);
        assertEquals(302, response.status);
        assertEquals("http://127.0.0.1:8080/works/1999.1/0042",
                     response.header("Location"));
    }

    /** WEB-2, 3.5 */
    public void testWithoutAHostThePathIsSentAsItIs() throws Exception {
        FakeRequest request = new FakeRequest("POST", "", "/go");
        request.send("to", new String[] {"/works/1999.1/0042"});
        assertEquals("/works/1999.1/0042",
                     asked(extras(), request).header("Location"));
    }

    /** WEB-2, 3.5: a whole address is left alone. */
    public void testAWholeAddressToGoToIsLeftAlone() throws Exception {
        FakeRequest request = new FakeRequest("POST", "", "/go");
        request.send("to", new String[] {"http://www.w3.org/"});
        request.headers.put("Host", "127.0.0.1:8080");
        assertEquals("http://www.w3.org/",
                     asked(extras(), request).header("Location"));
    }

    // Forms that send files (note WEB-3).

    private static final String BOUNDARY = "----------7d02e1a3b40116";

    /** Remembers what it was given, and fails when asked to. */
    private static class Keeper implements Action {
        Upload upload;
        String title;
        boolean asked;
        byte[] read;

        public Response answer(Request request) throws Exception {
            asked = true;
            upload = request.getUpload("paper");
            title = request.getParameter("title");
            if (upload != null) {
                FileInputStream in = new FileInputStream(upload.getFile());
                read = new byte[(int) upload.getLength()];
                int at = 0;
                while (at < read.length) {
                    at += in.read(read, at, read.length - at);
                }
                in.close();
            }
            if ("fail".equals(title)) {
                throw new IllegalStateException("as asked");
            }
            return Response.html("kept");
        }
    }

    private File directory;

    private DispatchServlet sending(Keeper keeper, Uploads uploads) {
        Log log = new Log("web", Level.INFO, new Destination[0]);
        Dispatcher dispatcher = new Dispatcher(new Route[] {
            new Route("POST", "/send", keeper),
        }, log);
        return new DispatchServlet(dispatcher, uploads, 1);
    }

    private Uploads uploads(long most) {
        directory = new File(System.getProperty("java.io.tmpdir"),
                             "servlet-uploads-" + System.currentTimeMillis());
        directory.mkdir();
        return new Uploads(directory.getPath(), most);
    }

    protected void tearDown() {
        if (directory != null) {
            String[] left = directory.list();
            for (int i = 0; left != null && i < left.length; i++) {
                new File(directory, left[i]).delete();
            }
            directory.delete();
        }
    }

    private static FakeRequest posting(String title, byte[] paper)
            throws Exception {
        String crlf = "\r\n";
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(("--" + BOUNDARY + crlf
                + "Content-Disposition: form-data; name=\"title\"" + crlf
                + crlf + title + crlf
                + "--" + BOUNDARY + crlf
                + "Content-Disposition: form-data; name=\"paper\";"
                + " filename=\"C:\\Papers\\manias.tex\"" + crlf
                + "Content-Type: application/x-tex" + crlf + crlf)
                .getBytes("8859_1"));
        body.write(paper);
        body.write((crlf + "--" + BOUNDARY + "--" + crlf).getBytes("8859_1"));
        FakeRequest request = new FakeRequest("POST", "/send", null);
        request.contentType = "multipart/form-data; boundary=" + BOUNDARY;
        request.body = body.toByteArray();
        return request;
    }

    /** WEB-3, 3.3, 6.2 */
    public void testAFormWithFilesReachesItsAction() throws Exception {
        Keeper keeper = new Keeper();
        byte[] paper = "\\documentclass{article}\r\n".getBytes("8859_1");
        FakeRequest request = posting("On Manias", paper);
        request.send("title", new String[] { "from the address" });
        FakeResponse response = asked(sending(keeper, uploads(100000)),
                                      request);
        assertEquals(200, response.status);
        assertEquals("On Manias", keeper.title);
        assertEquals("manias.tex", keeper.upload.getFileName());
        assertEquals("application/x-tex", keeper.upload.getContentType());
        assertEquals(new String(paper, "8859_1"),
                     new String(keeper.read, "8859_1"));
    }

    /** WEB-3, 4.2 */
    public void testTheFilesAreGoneOnceAnswered() throws Exception {
        Keeper keeper = new Keeper();
        asked(sending(keeper, uploads(100000)),
              posting("On Manias", new byte[3000]));
        assert("the file is still there", !keeper.upload.getFile().exists());
        assertEquals(0, directory.list().length);
    }

    /** WEB-3, 4.2 */
    public void testTheFilesAreGoneWhenTheActionFails() throws Exception {
        Keeper keeper = new Keeper();
        FakeResponse response = asked(sending(keeper, uploads(100000)),
                                      posting("fail", new byte[3000]));
        assertEquals(500, response.status);
        assertEquals(0, directory.list().length);
    }

    /** WEB-3, 5.1, 5.3, 5.5 */
    public void testTooMuchIsRefusedWithoutAnAction() throws Exception {
        Keeper keeper = new Keeper();
        FakeRequest request = posting("On Manias", new byte[3000]);
        FakeResponse response = asked(sending(keeper, uploads(1000)),
                                      request);
        assertEquals(413, response.status);
        assert("the action was asked", !keeper.asked);
        assert("the body was not read", request.bodyRead);
        assert(text(response), text(response).indexOf("<html>") >= 0);
        assertEquals(0, directory.list().length);
    }

    /** WEB-3, 5.2 */
    public void testWhatCannotBeReadIsRefusedWithoutAnAction()
            throws Exception {
        Keeper keeper = new Keeper();
        FakeRequest request = posting("On Manias", new byte[3000]);
        byte[] cut = new byte[request.body.length - 40];
        System.arraycopy(request.body, 0, cut, 0, cut.length);
        request.body = cut;
        FakeResponse response = asked(sending(keeper, uploads(100000)),
                                      request);
        assertEquals(400, response.status);
        assert("the action was asked", !keeper.asked);
        assertEquals(0, directory.list().length);
    }

    /** WEB-3, 5.4 */
    public void testWithNoPlaceForFilesTheyAreRefused() throws Exception {
        Keeper keeper = new Keeper();
        FakeResponse response = asked(sending(keeper, Uploads.NONE),
                                      posting("On Manias", new byte[10]));
        assertEquals(413, response.status);
        assert("the action was asked", !keeper.asked);
    }

    /** Every byte there is, forty times over: more than one piece. */
    private static File everyByte() throws Exception {
        File file = File.createTempFile("every", ".pdf");
        file.deleteOnExit();
        java.io.FileOutputStream out = new java.io.FileOutputStream(file);
        for (int n = 0; n < 40; n++) {
            for (int b = 0; b < 256; b++) {
                out.write(b);
            }
        }
        out.close();
        return file;
    }

    /** Answers with a file. */
    private static class FileSender implements Action {
        private File file;
        FileSender(File file) {
            this.file = file;
        }
        public Response answer(Request request) {
            return Response.file("application/pdf", file)
                    .withHeader("Last-Modified", "long ago");
        }
    }

    private static DispatchServlet sending(File file) {
        Log log = new Log("web", Level.INFO, new Destination[0]);
        return new DispatchServlet(new Dispatcher(new Route[] {
            new Route("GET", "/paper.pdf", new FileSender(file)),
        }, log), 1);
    }

    /** WEB-4, 3.2, 3.4 */
    public void testAFileIsSentAsItIs() throws Exception {
        File file = everyByte();
        FakeResponse response = asked(sending(file),
                new FakeRequest("GET", "", "/paper.pdf"));
        assertEquals(200, response.status);
        assertEquals("application/pdf", response.contentType);
        assertEquals(10240, response.contentLength);
        assertEquals("long ago", response.header("Last-Modified"));
        byte[] sent = response.bytes();
        assertEquals(10240, sent.length);
        for (int i = 0; i < sent.length; i++) {
            assertEquals("byte " + i, i % 256, sent[i] & 255);
        }
    }

    /** WEB-4, 3.3 */
    public void testHeadOfAFileSendsNoBytes() throws Exception {
        FakeResponse response = asked(sending(everyByte()),
                new FakeRequest("HEAD", "", "/paper.pdf"));
        assertEquals(200, response.status);
        assertEquals(10240, response.contentLength);
        assertEquals(0, response.bytes().length);
    }
}
