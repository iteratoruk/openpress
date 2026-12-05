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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a form that sends files sent (note WEB-3): its field texts
 * and its uploads.  The files of the uploads stay until remove() is
 * called.
 */
public class FormData {

    private Map texts = new HashMap();
    private Map uploads = new HashMap();

    /** Every file written for this body, uploads or not. */
    private List files = new ArrayList();

    /** The field texts by name; it cannot be changed. */
    public Map getTexts() {
        return Collections.unmodifiableMap(texts);
    }

    /** The uploads by the names of their fields; it cannot be changed. */
    public Map getUploads() {
        return Collections.unmodifiableMap(uploads);
    }

    /** Removes the files.  It may be called more than once. */
    public void remove() {
        for (int i = 0; i < files.size(); i++) {
            ((File) files.get(i)).delete();
        }
        files.clear();
    }

    /** The first text of a name is taken (WEB-3, 3.7). */
    void text(String field, String text) {
        if (!texts.containsKey(field)) {
            texts.put(field, text);
        }
    }

    boolean hasUpload(String field) {
        return uploads.containsKey(field);
    }

    void upload(Upload upload) {
        uploads.put(upload.getField(), upload);
    }

    void written(File file) {
        files.add(file);
    }
}
