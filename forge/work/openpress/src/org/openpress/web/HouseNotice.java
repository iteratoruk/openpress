/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 Open Press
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
package org.openpress.web;

import java.io.File;
import java.io.FileWriter;
import java.io.Writer;
import java.util.HashMap;
import java.util.Map;

import com.iterator.bind.Binder;
import com.iterator.commons.convert.ConverterRegistry;
import com.iterator.template.Templates;
import com.iterator.web.NoticePage;

/**
 * Sets in the house style the pages nobody designed (note
 * doc/style.txt, STYLE-1, 8): the notices of iterator-web, and the
 * pages the web server sends when it answers by itself.
 */
public class HouseNotice implements NoticePage {

    /**
     * What the web server has to say by itself (8.4): the status,
     * a title, a sentence in HTML.
     */
    private static final String[][] SERVERS = {
        { "403", "Not Open to Readers",
          "This address is not open to readers." },
        { "404", "Not Found", "There is nothing at this address." },
        { "500", "Not Answering Just Now",
          "The programs of the press are not answering.  Nothing that"
          + " the press holds is lost by it.  Please try again in a few"
          + " minutes." },
    };

    private Templates templates;

    public HouseNotice(Templates templates) {
        this.templates = templates;
    }

    public String page(int status, String title, String sentence)
            throws Exception {
        Map values = new HashMap();
        values.put("status", String.valueOf(status));
        values.put("title", title);
        values.put("sentence", sentence);
        return templates.render("site/notice.html", values);
    }

    /**
     * Writes the web server's own pages into a directory: 403.html,
     * 404.html and 500.html (STYLE-1, 8.4).
     */
    public void write(File directory) throws Exception {
        for (int i = 0; i < SERVERS.length; i++) {
            String page = page(Integer.parseInt(SERVERS[i][0]),
                               SERVERS[i][1], SERVERS[i][2]);
            // A template gives nothing outside ASCII (TEMPLATE-1).
            Writer writer = new FileWriter(
                    new File(directory, SERVERS[i][0] + ".html"));
            try {
                writer.write(page);
            } finally {
                writer.close();
            }
        }
    }

    /**
     * For the install script: writes the web server's own pages.
     *
     * <pre>
     *     java org.openpress.web.HouseNotice TEMPLATES DIRECTORY
     * </pre>
     */
    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !new File(args[1]).isDirectory()) {
            System.err.println("usage: java org.openpress.web.HouseNotice"
                               + " TEMPLATES DIRECTORY");
            System.exit(1);
        }
        new HouseNotice(new Templates(new File(args[0]),
                new Binder(new ConverterRegistry()))).write(new File(args[1]));
    }
}
