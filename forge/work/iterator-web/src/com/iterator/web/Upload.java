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

/**
 * A file sent with a form (note WEB-3), kept in a file of the
 * program's until the request has been answered.
 */
public class Upload {

    private String field;
    private String fileName;
    private String contentType;
    private long length;
    private File file;

    /**
     * @param fileName the name the browser gave the file, without
     *        any directory
     * @param contentType the type the browser gave it, or null
     * @param file where its bytes are
     */
    public Upload(String field, String fileName, String contentType,
                  long length, File file) {
        this.field = field;
        this.fileName = fileName;
        this.contentType = contentType;
        this.length = length;
        this.file = file;
    }

    /** The name of the field of the form it was sent in. */
    public String getField() {
        return field;
    }

    /** The name the browser gave it, without any directory. */
    public String getFileName() {
        return fileName;
    }

    /** The type the browser said it was, or null; not to be trusted. */
    public String getContentType() {
        return contentType;
    }

    /** Its length in bytes. */
    public long getLength() {
        return length;
    }

    /**
     * Where its bytes are.  The file is removed once the request has
     * been answered; an action that keeps it copies or renames it.
     */
    public File getFile() {
        return file;
    }
}
