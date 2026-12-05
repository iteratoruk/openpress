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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import junit.framework.TestCase;

/**
 * Reading a body that sends files.  The section numbers are those of
 * the note doc/web-3.txt (WEB-3).
 */
public class UploadsTest extends TestCase {

    private static final String BOUNDARY = "---------------------------7cf2a3"
                                           + "2d1f04b6";
    private static final String TYPE = "multipart/form-data; boundary="
                                       + BOUNDARY;

    private File directory;
    private Uploads uploads;

    public UploadsTest(String name) {
        super(name);
    }

    protected void setUp() {
        directory = new File(System.getProperty("java.io.tmpdir"),
                             "uploads-test-" + System.currentTimeMillis());
        directory.mkdir();
        uploads = new Uploads(directory.getPath(), 1000000);
    }

    protected void tearDown() {
        String[] left = directory.list();
        for (int i = 0; left != null && i < left.length; i++) {
            new File(directory, left[i]).delete();
        }
        directory.delete();
    }

    /** A body as a browser writes one. */
    private static class Body {
        private ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        Body line(String text) throws IOException {
            bytes.write(text.getBytes("UTF8"));
            bytes.write('\r');
            bytes.write('\n');
            return this;
        }

        Body text(String name, String value) throws IOException {
            return line("--" + BOUNDARY)
                .line("Content-Disposition: form-data; name=\"" + name + "\"")
                .line("")
                .line(value);
        }

        Body file(String name, String fileName, String type, byte[] content)
                throws IOException {
            line("--" + BOUNDARY);
            line("Content-Disposition: form-data; name=\"" + name
                 + "\"; filename=\"" + fileName + "\"");
            if (type != null) {
                line("Content-Type: " + type);
            }
            line("");
            bytes.write(content);
            return line("");
        }

        byte[] end() throws IOException {
            line("--" + BOUNDARY + "--");
            return bytes.toByteArray();
        }

        byte[] unfinished() {
            return bytes.toByteArray();
        }
    }

    private FormData read(byte[] body) throws Exception {
        return uploads.read(TYPE, body.length, new ByteArrayInputStream(body));
    }

    private int refusal(String type, int length, byte[] body)
            throws Exception {
        return refusal(type, length, new ByteArrayInputStream(body));
    }

    private int refusal(String type, int length, InputStream body)
            throws Exception {
        try {
            uploads.read(type, length, body);
        } catch (RefusedBody e) {
            return e.getStatus();
        }
        fail("the body was not refused");
        return 0;
    }

    private static byte[] contents(File file) throws IOException {
        InputStream in = new FileInputStream(file);
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
            all.write(buffer, 0, n);
        }
        in.close();
        return all.toByteArray();
    }

    private void assertSameBytes(byte[] expected, byte[] actual) {
        assertEquals("length", expected.length, actual.length);
        for (int i = 0; i < expected.length; i++) {
            if (expected[i] != actual[i]) {
                fail("byte " + i + " is " + actual[i] + ", not "
                     + expected[i]);
            }
        }
    }

    /** Every byte value, and lines that nearly look like a boundary. */
    private static byte[] awkward() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (int round = 0; round < 40; round++) {
            for (int b = 0; b < 256; b++) {
                bytes.write(b);
            }
            bytes.write(("\r\n--" + BOUNDARY.substring(0, 20) + "\r\n")
                        .getBytes("8859_1"));
            bytes.write(("\r\n-" + BOUNDARY + "\r\n").getBytes("8859_1"));
            bytes.write("\r\r\n\n--\r\n".getBytes("8859_1"));
        }
        return bytes.toByteArray();
    }

    private int filesLeft() {
        return directory.list().length;
    }

    /** 3.2, 3.3 */
    public void testFieldTextsAreTheTexts() throws Exception {
        FormData data = read(new Body().text("title", "On Manias")
                                       .text("token", "abc123").end());
        assertEquals("On Manias", data.getTexts().get("title"));
        assertEquals("abc123", data.getTexts().get("token"));
        assertEquals(0, data.getUploads().size());
    }

    /** 3.2, 3.8, 6.2 */
    public void testAFileArrivesByteForByte() throws Exception {
        byte[] content = awkward();
        FormData data = read(new Body().text("title", "On Manias")
                .file("paper", "paper.tex", "application/x-tex", content)
                .end());
        Upload upload = (Upload) data.getUploads().get("paper");
        assert("no upload", upload != null);
        assertEquals("paper", upload.getField());
        assertEquals("paper.tex", upload.getFileName());
        assertEquals("application/x-tex", upload.getContentType());
        assertEquals(content.length, upload.getLength());
        assertSameBytes(content, contents(upload.getFile()));
        assertEquals("On Manias", data.getTexts().get("title"));
    }

    /** 3.8: a file that ends in a line ending keeps it. */
    public void testAFileEndingInALineEndingKeepsIt() throws Exception {
        byte[] content = "\\end{document}\r\n\r\n".getBytes("8859_1");
        FormData data = read(new Body().file("paper", "paper.tex", null,
                                             content).end());
        assertSameBytes(content, contents(
                ((Upload) data.getUploads().get("paper")).getFile()));
    }

    /** 3.2: several files, and an empty one. */
    public void testSeveralFiles() throws Exception {
        FormData data = read(new Body()
                .file("paper", "paper.tex", "text/plain", "x".getBytes())
                .file("figure", "one.eps", "application/postscript",
                      "%!PS".getBytes())
                .file("notes", "empty.txt", "text/plain", new byte[0])
                .end());
        assertEquals(3, data.getUploads().size());
        assertEquals(0, ((Upload) data.getUploads().get("notes")).getLength());
        assertEquals(4, ((Upload) data.getUploads().get("figure")).getLength());
    }

    /** 3.4 */
    public void testTextsAndNamesAreUtf8() throws Exception {
        String zoe = "Zo" + (char) 235;
        String lodz = (char) 321 + "" + (char) 243 + "d" + (char) 378;
        FormData data = read(new Body().text("name", zoe)
                .file("paper", lodz + ".tex", null, "x".getBytes()).end());
        assertEquals(zoe, data.getTexts().get("name"));
        assertEquals(lodz + ".tex",
                     ((Upload) data.getUploads().get("paper")).getFileName());
    }

    /** 3.5 */
    public void testOnlyTheNameOfTheFileIsKept() throws Exception {
        FormData data = read(new Body()
                .file("a", "C:\\My Documents\\paper.tex", null, "x".getBytes())
                .file("b", "/home/miles/figures/one.eps", null, "x".getBytes())
                .file("c", "../../etc/passwd", null, "x".getBytes())
                .end());
        assertEquals("paper.tex",
                     ((Upload) data.getUploads().get("a")).getFileName());
        assertEquals("one.eps",
                     ((Upload) data.getUploads().get("b")).getFileName());
        assertEquals("passwd",
                     ((Upload) data.getUploads().get("c")).getFileName());
    }

    /** 4.1: every file is in the directory, whatever its name. */
    public void testTheFilesAreKeptInTheDirectory() throws Exception {
        FormData data = read(new Body()
                .file("c", "../../etc/passwd", null, "x".getBytes())
                .file("d", "paper.tex", null, "x".getBytes()).end());
        Upload c = (Upload) data.getUploads().get("c");
        Upload d = (Upload) data.getUploads().get("d");
        assertEquals(directory.getCanonicalPath(),
                     c.getFile().getParentFile().getCanonicalPath());
        assert("the file is named after the upload",
               !"paper.tex".equals(d.getFile().getName()));
        assertEquals(2, filesLeft());
    }

    /** 3.6 */
    public void testAnEmptyFileFieldIsNoUpload() throws Exception {
        FormData data = read(new Body().text("title", "On Manias")
                .file("paper", "", "application/octet-stream", new byte[0])
                .end());
        assertEquals(null, data.getUploads().get("paper"));
        assertEquals(0, filesLeft());
    }

    /** 3.7 */
    public void testTheFirstOfANameIsTaken() throws Exception {
        FormData data = read(new Body().text("title", "first")
                .text("title", "second")
                .file("paper", "one.tex", null, "one".getBytes())
                .file("paper", "two.tex", null, "two".getBytes()).end());
        assertEquals("first", data.getTexts().get("title"));
        assertEquals("one.tex",
                     ((Upload) data.getUploads().get("paper")).getFileName());
        assertEquals(1, filesLeft());
    }

    /** RFC 2046, 5.1.1: what comes before the first boundary and after
     *  the last is no part. */
    public void testThePreambleAndEpilogueAreIgnored() throws Exception {
        byte[] middle = new Body().text("title", "On Manias").end();
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        all.write("This is a preamble.\r\n".getBytes("8859_1"));
        all.write(middle);
        for (int i = 0; i < 2000; i++) {
            all.write("An epilogue.\r\n".getBytes("8859_1"));
        }
        ByteArrayInputStream in = new ByteArrayInputStream(all.toByteArray());
        FormData data = uploads.read(TYPE, all.size(), in);
        assertEquals("On Manias", data.getTexts().get("title"));
        assertEquals(1, data.getTexts().size());
        // 5.3: and the epilogue is read, though not kept.
        assertEquals(0, in.available());
    }

    /** 3.1: the boundary may be quoted, and the type in any capitals. */
    public void testAQuotedBoundary() throws Exception {
        byte[] body = new Body().text("title", "On Manias").end();
        FormData data = uploads.read("Multipart/Form-Data; boundary=\""
                + BOUNDARY + "\"", body.length, new ByteArrayInputStream(body));
        assertEquals("On Manias", data.getTexts().get("title"));
    }

    /** 3.1 */
    public void testOnlyAFormThatSendsFilesIsOurs() {
        assert(Uploads.isFormData(TYPE));
        assert(Uploads.isFormData("multipart/form-data;boundary=x"));
        assert(!Uploads.isFormData("application/x-www-form-urlencoded"));
        assert(!Uploads.isFormData("multipart/mixed; boundary=x"));
        assert(!Uploads.isFormData(null));
    }

    /** 5.1, 5.3: said to be too long, it is read and dropped. */
    public void testABodySaidToBeTooLongIsReadAndDropped() throws Exception {
        byte[] body = new Body().file("paper", "big.tex", null,
                                      new byte[1500000]).end();
        ByteArrayInputStream in = new ByteArrayInputStream(body);
        assertEquals(413, refusal(TYPE, body.length, in));
        assertEquals(0, in.available());
        assertEquals(0, filesLeft());
    }

    /** 5.3: said to be longer than four times the most, it is not
     *  read at all. */
    public void testABodySaidToBeFarTooLongIsNotRead() throws Exception {
        InputStream unreadable = new InputStream() {
            public int read() throws IOException {
                throw new IOException("read");
            }
        };
        assertEquals(413, refusal(TYPE, 4000001, unreadable));
    }

    /** 5.1, 5.3: of no said length, what follows the most is dropped. */
    public void testABodyOfNoSaidLengthIsDroppedAfterTheMost()
            throws Exception {
        byte[] body = new Body().file("paper", "big.tex", null,
                                      new byte[1100000]).end();
        ByteArrayInputStream in = new ByteArrayInputStream(body);
        assertEquals(413, refusal(TYPE, -1, in));
        assertEquals(0, in.available());
        assertEquals(0, filesLeft());
    }

    /** 5.3: of no said length, it is read no further than four times
     *  the most. */
    public void testABodyFarTooLongIsReadNoFurther() throws Exception {
        byte[] body = new Body().file("paper", "big.tex", null,
                                      new byte[4500000]).end();
        ByteArrayInputStream in = new ByteArrayInputStream(body);
        assertEquals(413, refusal(TYPE, -1, in));
        assertEquals(body.length - 4000000, in.available());
        assertEquals(0, filesLeft());
    }

    /** 5.2, 5.3: what is wrong half way is refused and the rest read. */
    public void testWhatIsWrongHalfWayIsReadToTheEnd() throws Exception {
        byte[] body = new Body().line("--" + BOUNDARY)
                .line("Content-Disposition: form-data")
                .line("").line("x")
                .file("paper", "paper.tex", null, new byte[500000]).end();
        ByteArrayInputStream in = new ByteArrayInputStream(body);
        assertEquals(400, refusal(TYPE, body.length, in));
        assertEquals(0, in.available());
    }

    /** 5.1: the most allowed is allowed. */
    public void testABodyOfTheMostIsTaken() throws Exception {
        byte[] body = new Body().text("title", "On Manias").end();
        Uploads small = new Uploads(directory.getPath(), body.length);
        FormData data = small.read(TYPE, body.length,
                                   new ByteArrayInputStream(body));
        assertEquals("On Manias", data.getTexts().get("title"));
    }

    /** 5.2 */
    public void testWhatCannotBeReadIsABadRequest() throws Exception {
        byte[] good = new Body().text("title", "On Manias").end();
        assertEquals(400, refusal("multipart/form-data", good.length, good));
        byte[] unfinished = new Body().text("title", "On Manias")
                .file("paper", "paper.tex", null, new byte[5000])
                .unfinished();
        assertEquals(400, refusal(TYPE, unfinished.length, unfinished));
        byte[] nameless = new Body().line("--" + BOUNDARY)
                .line("Content-Disposition: form-data")
                .line("").line("x").end();
        assertEquals(400, refusal(TYPE, nameless.length, nameless));
        assertEquals(0, filesLeft());
    }

    /** 5.4 */
    public void testWithoutADirectoryEveryBodyIsTooLong() throws Exception {
        byte[] body = new Body().text("title", "On Manias").end();
        try {
            Uploads.NONE.read(TYPE, body.length,
                              new ByteArrayInputStream(body));
            fail("not refused");
        } catch (RefusedBody e) {
            assertEquals(413, e.getStatus());
        }
    }

    /** 4.2 */
    public void testRemovingTheFiles() throws Exception {
        FormData data = read(new Body()
                .file("paper", "paper.tex", null, "x".getBytes())
                .file("figure", "one.eps", null, "x".getBytes()).end());
        assertEquals(2, filesLeft());
        data.remove();
        assertEquals(0, filesLeft());
        data.remove();
    }

    /** 1: a large file arrives whole. */
    public void testALargeFile() throws Exception {
        byte[] content = new byte[900000];
        for (int i = 0; i < content.length; i++) {
            content[i] = (byte) (i * 7 + i / 251);
        }
        FormData data = read(new Body()
                .file("paper", "big.ps", null, content).end());
        assertSameBytes(content, contents(
                ((Upload) data.getUploads().get("paper")).getFile()));
    }
}
