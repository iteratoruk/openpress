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

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Where the files sent with forms are kept while a request is
 * answered, and the most a body may be; and the reading of such a
 * body (note WEB-3).  One may be shared by any number of requests at
 * once.
 */
public class Uploads {

    /** No place for files: every form that sends them is refused. */
    public static final Uploads NONE = new Uploads(null, 0);

    private static final String FORM_DATA = "multipart/form-data";

    private File directory;
    private long mostBytes;

    /**
     * @param directory where the files are written; nothing else
     *        may be kept there (WEB-3, 4.3)
     * @param mostBytes the longest body taken
     */
    public Uploads(String directory, long mostBytes) {
        this.directory = directory == null ? null : new File(directory);
        this.mostBytes = mostBytes;
    }

    /** Whether a request of this content type sends a form with files. */
    public static boolean isFormData(String contentType) {
        if (contentType == null) {
            return false;
        }
        int semicolon = contentType.indexOf(';');
        String type = semicolon < 0 ? contentType
                                    : contentType.substring(0, semicolon);
        return FORM_DATA.equals(type.trim().toLowerCase());
    }

    /**
     * Reads a body, and then what remains of it up to four times the
     * most taken (WEB-3, 5.3).  When it is refused, any file written
     * for it has already been removed.
     *
     * @param length its length, as the request says, or -1
     * @return its texts and uploads; the caller removes the files
     * @exception RefusedBody if it is too long or cannot be read
     */
    public FormData read(String contentType, int length, InputStream body)
            throws RefusedBody {
        if (directory == null) {
            throw new RefusedBody(413, "there is no place for uploads");
        }
        long bound = 4 * mostBytes;
        if (length > bound) {
            throw new RefusedBody(413, "a body of " + length
                                  + " bytes is said to be coming; not read");
        }
        Limited limited = new Limited(body, length, mostBytes, bound);
        FormData data = new FormData();
        boolean read = false;
        try {
            if (length > mostBytes) {
                throw new RefusedBody(413, "a body of " + length
                                      + " bytes is said to be coming");
            }
            String boundary = parameter(contentType, "boundary");
            if (boundary == null || "".equals(boundary)) {
                throw new RefusedBody(400, "no boundary is named");
            }
            new Reader(limited, boundary).readInto(data);
            read = true;
            return data;
        } catch (TooLong e) {
            throw new RefusedBody(413, "the body is longer than "
                                  + mostBytes + " bytes");
        } catch (IOException e) {
            throw new RefusedBody(400, "the body could not be read: "
                                  + e.getMessage());
        } finally {
            if (!read) {
                data.remove();
            }
            limited.drain();
        }
    }

    /**
     * The value of a parameter of a header ("name" of
     * 'form-data; name="paper"'), or null.  A quoted value runs to
     * the next quotation mark: browsers write a path on Windows
     * with its backslashes as they are, not as escapes.
     */
    static String parameter(String header, String wanted) {
        if (header == null) {
            return null;
        }
        int at = header.indexOf(';');
        while (at >= 0) {
            int equals = header.indexOf('=', at + 1);
            if (equals < 0) {
                return null;
            }
            String name = header.substring(at + 1, equals).trim()
                    .toLowerCase();
            int from = equals + 1;
            while (from < header.length() && header.charAt(from) == ' ') {
                from++;
            }
            String value;
            if (from < header.length() && header.charAt(from) == '"') {
                int close = header.indexOf('"', from + 1);
                if (close < 0) {
                    close = header.length();
                }
                value = header.substring(from + 1, close);
                at = header.indexOf(';', close);
            } else {
                at = header.indexOf(';', from);
                value = header.substring(from, at < 0 ? header.length() : at)
                        .trim();
            }
            if (wanted.equals(name)) {
                return value;
            }
        }
        return null;
    }

    /** What follows the last stroke of either kind (WEB-3, 3.5). */
    static String withoutDirectory(String fileName) {
        int stroke = Math.max(fileName.lastIndexOf('/'),
                              fileName.lastIndexOf('\\'));
        return fileName.substring(stroke + 1);
    }

    /** More is sent than is taken. */
    private static class TooLong extends IOException {
    }

    /**
     * A body read no further than it said it was, refused once it
     * goes past the most taken, and drained no further than the
     * bound.
     */
    private static class Limited extends InputStream {
        private InputStream in;

        /** Bytes the request said remain, or below nought if unsaid. */
        private long said;

        /** Bytes read so far. */
        private long count;

        private long most;
        private long bound;

        Limited(InputStream in, long said, long most, long bound) {
            this.in = in;
            this.said = said;
            this.most = most;
            this.bound = bound;
        }

        public int read() throws IOException {
            byte[] one = new byte[1];
            return read(one, 0, 1) < 0 ? -1 : one[0] & 0xff;
        }

        public int read(byte[] into, int from, int wanted)
                throws IOException {
            if (said == 0) {
                return -1;
            }
            if (count >= most) {
                if (in.read() < 0) {
                    return -1;
                }
                counted(1);
                throw new TooLong();
            }
            int got = in.read(into, from, asked(wanted, most));
            counted(got);
            return got;
        }

        /**
         * Reads and drops what remains, up to the bound.  A fault in
         * reading is no matter now: only the answer is.
         */
        void drain() {
            // mm 02.40: yes, we read megabytes only to throw them
            // away.  If we answer before the body is all read,
            // mod_jserv resets the connection and the reader gets
            // Apache's 500 in place of our 413.
            byte[] dropped = new byte[8192];
            try {
                while (said != 0 && count < bound) {
                    int got = in.read(dropped, 0,
                                      asked(dropped.length, bound));
                    if (got < 0) {
                        return;
                    }
                    counted(got);
                }
            } catch (IOException e) {
                return;
            }
        }

        private int asked(int wanted, long limit) {
            long asked = Math.min(wanted, limit - count);
            if (said > 0) {
                asked = Math.min(asked, said);
            }
            return (int) asked;
        }

        private void counted(int got) {
            if (got > 0) {
                count += got;
                if (said > 0) {
                    said -= got;
                }
            }
        }
    }

    /** Reads one body (RFC 2046, 5.1.1, and RFC 2388). */
    private class Reader {
        private InputStream in;
        private byte[] buffer = new byte[8192];
        private int at;
        private int end;
        private boolean ended;

        /** CR LF "--" and the boundary. */
        private byte[] delimiter;

        Reader(InputStream in, String boundary) throws IOException {
            this.in = in;
            delimiter = ("\r\n--" + boundary).getBytes("8859_1");
            if (delimiter.length > 100) {
                throw new IOException("the boundary is too long");
            }
            // The first boundary may begin the body, with no line
            // ending before it: as if there had been one.
            buffer[0] = (byte) '\r';
            buffer[1] = (byte) '\n';
            end = 2;
        }

        void readInto(FormData data) throws IOException {
            copy(null);
            while (true) {
                if (fill(2) && buffer[at] == '-' && buffer[at + 1] == '-') {
                    // The closing boundary; the rest is not ours.
                    return;
                }
                line();
                String disposition = null;
                String type = null;
                for (String line = line(); line.length() > 0; line = line()) {
                    int colon = line.indexOf(':');
                    if (colon < 0) {
                        throw new IOException("a header of a part has no"
                                              + " colon");
                    }
                    String name = line.substring(0, colon).trim()
                            .toLowerCase();
                    String value = line.substring(colon + 1).trim();
                    if ("content-disposition".equals(name)) {
                        disposition = value;
                    } else if ("content-type".equals(name)) {
                        type = value;
                    }
                }
                part(data, disposition, type);
            }
        }

        private void part(FormData data, String disposition, String type)
                throws IOException {
            String field = parameter(disposition, "name");
            if (field == null || "".equals(field)) {
                throw new IOException("a part has no name");
            }
            String fileName = parameter(disposition, "filename");
            if (fileName == null) {
                ByteArrayOutputStream text = new ByteArrayOutputStream();
                copy(text);
                data.text(field, new String(text.toByteArray(), "UTF8"));
            } else if ("".equals(fileName) || data.hasUpload(field)) {
                copy(null);
            } else {
                File file = File.createTempFile("upload", ".part", directory);
                data.written(file);
                OutputStream out = new BufferedOutputStream(
                        new FileOutputStream(file));
                long length;
                try {
                    length = copy(out);
                } finally {
                    out.close();
                }
                data.upload(new Upload(field, withoutDirectory(fileName),
                                       type, length, file));
            }
        }

        /**
         * Copies to the next delimiter, which is read and not copied.
         *
         * @param out where to, or null to drop what is read
         * @return the bytes copied
         */
        private long copy(OutputStream out) throws IOException {
            long copied = 0;
            while (true) {
                if (at == end && !fill(1)) {
                    throw new IOException("the body ends inside a part");
                }
                int cr = at;
                while (cr < end && buffer[cr] != '\r') {
                    cr++;
                }
                if (cr > at) {
                    if (out != null) {
                        out.write(buffer, at, cr - at);
                    }
                    copied += cr - at;
                    at = cr;
                    continue;
                }
                if (fill(delimiter.length) && isDelimiter()) {
                    at += delimiter.length;
                    return copied;
                }
                if (out != null) {
                    out.write(buffer[at]);
                }
                copied++;
                at++;
            }
        }

        private boolean isDelimiter() {
            for (int i = 0; i < delimiter.length; i++) {
                if (buffer[at + i] != delimiter[i]) {
                    return false;
                }
            }
            return true;
        }

        /** The next line, without its CR LF, read as UTF-8. */
        private String line() throws IOException {
            int searched = 0;
            while (true) {
                for (int i = at + searched; i + 1 < end; i++) {
                    if (buffer[i] == '\r' && buffer[i + 1] == '\n') {
                        String line = new String(buffer, at, i - at, "UTF8");
                        at = i + 2;
                        return line;
                    }
                }
                searched = Math.max(0, end - at - 1);
                if (end - at >= buffer.length) {
                    throw new IOException("a line of headers is too long");
                }
                if (!fill(end - at + 1)) {
                    throw new IOException("the body ends inside the headers"
                                          + " of a part");
                }
            }
        }

        /**
         * Has at least that many bytes waiting, unless the body ends
         * first.
         *
         * @return whether it has
         */
        private boolean fill(int wanted) throws IOException {
            while (end - at < wanted) {
                if (ended) {
                    return false;
                }
                if (buffer.length - at < wanted) {
                    System.arraycopy(buffer, at, buffer, 0, end - at);
                    end -= at;
                    at = 0;
                }
                int got = in.read(buffer, end, buffer.length - end);
                if (got < 0) {
                    ended = true;
                } else {
                    end += got;
                }
            }
            return true;
        }
    }
}
