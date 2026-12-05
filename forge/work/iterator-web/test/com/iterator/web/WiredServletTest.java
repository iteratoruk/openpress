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
import java.io.FileWriter;
import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.UnavailableException;

import junit.framework.TestCase;

/**
 * The servlet making its components from a wiring, section 7.5 of
 * doc/web.txt.
 */
public class WiredServletTest extends TestCase {

    private File wiring;

    public WiredServletTest(String name) {
        super(name);
    }

    protected void setUp() {
        wiring = new File("/tmp/wired-servlet-test-"
                          + System.currentTimeMillis());
        Lamp.lit = 0;
    }

    protected void tearDown() {
        wiring.delete();
    }

    private void write(String text) throws IOException {
        FileWriter writer = new FileWriter(wiring);
        writer.write(text);
        writer.close();
    }

    private static String table(String name) {
        return name + ": { class: \"com.iterator.web.Dispatcher\",\n"
            + "    args: [[{ class: \"com.iterator.web.Route\",\n"
            + "              args: [\"GET\", \"/lamp\", { ref: \"lamp\" }] }],\n"
            + "           { ref: \"log\" }] },\n"
            + "  lamp: { class: \"com.iterator.web.Lamp\",\n"
            + "          start: \"light\", stop: \"dim\" },\n"
            + "  log: { class: \"com.iterator.commons.log.Log\",\n"
            + "         args: [\"web\",\n"
            + "                { class: \"com.iterator.commons.log.Level\",\n"
            + "                  method: \"named\", args: [\"info\"] },\n"
            + "                []] }";
    }

    private FakeConfig config() {
        FakeConfig config = new FakeConfig();
        config.parameters.put("wiring", wiring.getPath());
        return config;
    }

    private static String asked(DispatchServlet servlet) throws Exception {
        FakeResponse response = new FakeResponse();
        servlet.service(new FakeRequest("GET", "", "/lamp"), response);
        return response.status + " " + new String(response.bytes(), "UTF8");
    }

    public void testComponentsAreMadeAndStartedAndAtTheEndStopped()
            throws Exception {
        write("{ " + table("dispatcher") + " }");
        DispatchServlet servlet = new DispatchServlet();
        servlet.init(config());
        assertEquals("200 lit 1", asked(servlet));
        servlet.destroy();
        assertEquals(0, Lamp.lit);
    }

    public void testTheDispatcherMayGoByAnotherName() throws Exception {
        write("{ " + table("pages") + " }");
        FakeConfig config = config();
        config.parameters.put("dispatcher", "pages");
        DispatchServlet servlet = new DispatchServlet();
        servlet.init(config);
        assertEquals("200 lit 1", asked(servlet));
        servlet.destroy();
    }

    private void assertUnavailable(FakeConfig config, String because)
            throws ServletException {
        try {
            new DispatchServlet().init(config);
            fail("initialised");
        } catch (UnavailableException e) {
            assert(e.getMessage(), e.getMessage().indexOf(because) >= 0);
        }
    }

    public void testWithoutAWiringItIsUnavailable() throws Exception {
        assertUnavailable(new FakeConfig(), "wiring");
    }

    public void testAMistakenWiringIsReportedWithItsFile() throws Exception {
        write("{ dispatcher: { class: \"no.such.Class\" } }");
        assertUnavailable(config(), wiring.getPath() + ": ");
    }

    public void testADispatcherThatIsNotOneIsReported() throws Exception {
        write("{ " + table("pages") + " }");
        assertUnavailable(config(), "dispatcher");
        FakeConfig config = config();
        config.parameters.put("dispatcher", "lamp");
        assertUnavailable(config, "lamp");
    }

    public void testComponentsThatWillNotStartAreReported() throws Exception {
        write("{ " + table("dispatcher") + ",\n"
              + "  broken: { class: \"com.iterator.web.Lamp\","
              + " start: \"explode\" } }");
        assertUnavailable(config(), "explode");
    }

    // Forms that send files (WEB-3, 6.1).

    private static final String SENT = "--xyz\r\n"
        + "Content-Disposition: form-data; name=\"paper\";"
        + " filename=\"manias.tex\"\r\n\r\nx\r\n--xyz--\r\n";

    private static String places(String name, String directory) {
        return name + ": { class: \"com.iterator.web.Uploads\",\n"
            + "    args: [\"" + directory + "\", \"100000\"] }";
    }

    private static String sending(String name) {
        return name + ": { class: \"com.iterator.web.Dispatcher\",\n"
            + "    args: [[{ class: \"com.iterator.web.Route\",\n"
            + "              args: [\"POST\", \"/send\",\n"
            + "                     { class: \"com.iterator.web.FileNamer\" }]"
            + " }],\n"
            + "           { ref: \"log\" }] },\n"
            + "  log: { class: \"com.iterator.commons.log.Log\",\n"
            + "         args: [\"web\",\n"
            + "                { class: \"com.iterator.commons.log.Level\",\n"
            + "                  method: \"named\", args: [\"info\"] },\n"
            + "                []] }";
    }

    private static String sent(DispatchServlet servlet) throws Exception {
        FakeRequest request = new FakeRequest("POST", "", "/send");
        request.contentType = "multipart/form-data; boundary=xyz";
        request.body = SENT.getBytes("8859_1");
        FakeResponse response = new FakeResponse();
        servlet.service(request, response);
        return response.status + " " + new String(response.bytes(), "UTF8");
    }

    public void testUploadsAreTheComponentSoNamed() throws Exception {
        write("{ " + sending("dispatcher") + ",\n"
              + places("uploads", "/tmp") + " }");
        DispatchServlet servlet = new DispatchServlet();
        servlet.init(config());
        assertEquals("200 manias.tex", sent(servlet));
        servlet.destroy();
    }

    public void testUploadsMayGoByAnotherName() throws Exception {
        write("{ " + sending("dispatcher") + ",\n"
              + places("files", "/tmp") + " }");
        FakeConfig config = config();
        config.parameters.put("uploads", "files");
        DispatchServlet servlet = new DispatchServlet();
        servlet.init(config);
        assertEquals("200 manias.tex", sent(servlet));
        servlet.destroy();
    }

    public void testWithoutUploadsFilesAreRefused() throws Exception {
        write("{ " + sending("dispatcher") + " }");
        DispatchServlet servlet = new DispatchServlet();
        servlet.init(config());
        assert(sent(servlet).startsWith("413 "));
        servlet.destroy();
    }

    public void testUploadsNamedButMissingOrWrongAreReported()
            throws Exception {
        write("{ " + sending("dispatcher") + " }");
        FakeConfig config = config();
        config.parameters.put("uploads", "files");
        assertUnavailable(config, "files");
        config.parameters.put("uploads", "log");
        assertUnavailable(config, "log");
    }
}
