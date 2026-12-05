/*
 * iterator-template: pages and letters from templates.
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
package com.iterator.template;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import com.iterator.bind.Binder;
import com.iterator.commons.StringUtil;

/**
 * The templates under one directory, from which pages and letters
 * are rendered.
 *
 * <pre>
 *     Templates templates = new Templates(
 *             new File("/usr/share/openpress/templates"), binder);
 *     Map values = new HashMap();
 *     values.put("paper", paper);
 *     String page = templates.render("paper/show.html", values);
 * </pre>
 *
 * <p>A template whose name ends ".html" is HTML, and every value put
 * into it is escaped unless the template says otherwise.  The note
 * doc/template.txt has the whole of it.  This may be used by many
 * threads at once.
 */
public class Templates {

    private File directory;
    private Binder binder;

    /** The templates read so far, each a Read, by name. */
    private Map read = new HashMap();

    private static class Read {
        Template template;
        long modified;
        long length;
    }

    /**
     * @param binder follows the paths in templates and makes text
     *        of the values they lead to
     */
    public Templates(File directory, Binder binder) {
        this.directory = directory;
        this.binder = binder;
    }

    /**
     * Renders a template.
     *
     * @param name the template's path below the directory
     * @param values what the template may put in, by name
     * @return the finished text, entire
     * @exception TemplateException if there is no such template, it
     *            is mistaken, or it cannot be rendered with these
     *            values
     */
    public String render(String name, Map values) {
        StringBuffer out = new StringBuffer();
        template(name).render(new Scope(values, null, binder), out, this,
                              new ArrayList());
        return out.toString();
    }

    /** The template of that name, read again if its file has changed. */
    synchronized Template template(String name) {
        File file = new File(directory, checked(name));
        if (!file.isFile()) {
            throw new TemplateException("there is no template " + name);
        }
        Read had = (Read) read.get(name);
        // The time of a file is kept to the second only, so a file
        // changed twice in a second shows it by its length if at all.
        if (had == null || had.modified != file.lastModified()
                || had.length != file.length()) {
            had = new Read();
            had.modified = file.lastModified();
            had.length = file.length();
            try {
                had.template = new Template(name, text(file));
            } catch (IOException e) {
                throw new TemplateException("template " + name + ": " + e);
            }
            read.put(name, had);
        }
        return had.template;
    }

    /** A name, if it is one that stays under the directory. */
    private static String checked(String name) {
        String[] parts = StringUtil.split(name, '/');
        boolean good = name.length() > 0;
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].length() == 0 || "..".equals(parts[i])
                    || ".".equals(parts[i])) {
                good = false;
            }
        }
        if (!good) {
            throw new TemplateException("\"" + name + "\" is not the name of"
                                        + " a template");
        }
        return name;
    }

    private static String text(File file) throws IOException {
        Reader in = new FileReader(file);
        try {
            StringBuffer text = new StringBuffer();
            char[] some = new char[4096];
            for (int n = in.read(some); n >= 0; n = in.read(some)) {
                text.append(some, 0, n);
            }
            return text.toString();
        } finally {
            in.close();
        }
    }
}
