/*
 * iterator-sql: statements of SQL, written by hand, bound to objects.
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
package com.iterator.sql;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The statements of one statement file, by name.  A statement file is
 * a file of SQL in which each statement has a heading:
 *
 * <pre>
 * -- name: manuscript.byId
 * select id, title
 *   from manuscript
 *  where id = :id;
 * </pre>
 */
public class StatementFile {

    private static final String HEADING = "name:";

    private List names = new ArrayList();
    private Map statements = new HashMap();

    /**
     * Reads a whole file.  The reader is not closed.
     *
     * @exception IllegalArgumentException if there is a mistake in the file
     */
    public StatementFile(Reader file) throws IOException {
        BufferedReader lines = new BufferedReader(file);
        String name = null;
        int headingAt = 0;
        StringBuffer text = new StringBuffer();
        int number = 0;
        for (String line = lines.readLine(); line != null;
                line = lines.readLine()) {
            number++;
            String heading = headingIn(line);
            if (heading == null) {
                text.append(line).append('\n');
                continue;
            }
            if (name != null) {
                keep(name, text.toString(), headingAt);
            }
            if (heading.length() == 0) {
                throw mistake(number, "a heading with no name");
            }
            if (statements.containsKey(heading)) {
                throw mistake(number, "the name " + heading
                              + " is used a second time");
            }
            name = heading;
            headingAt = number;
            text.setLength(0);
        }
        if (name != null) {
            keep(name, text.toString(), headingAt);
        }
    }

    /** The name in a heading; null if the line is not a heading. */
    private static String headingIn(String line) {
        String trimmed = line.trim();
        if (!trimmed.startsWith("--")) {
            return null;
        }
        String comment = trimmed.substring(2).trim();
        if (!comment.startsWith(HEADING)) {
            return null;
        }
        return comment.substring(HEADING.length()).trim();
    }

    private void keep(String name, String text, int headingAt) {
        String statement = text.trim();
        if (statement.endsWith(";")) {
            statement = statement.substring(0, statement.length() - 1).trim();
        }
        if (statement.length() == 0) {
            throw mistake(headingAt, "no statement under the heading " + name);
        }
        names.add(name);
        statements.put(name, new StatementText(statement));
    }

    private static IllegalArgumentException mistake(int line, String what) {
        return new IllegalArgumentException("line " + line + ": " + what);
    }

    /**
     * The statement of that name.
     *
     * @exception IllegalArgumentException if the file has none
     */
    public StatementText get(String name) {
        StatementText statement = (StatementText) statements.get(name);
        if (statement == null) {
            throw new IllegalArgumentException("no statement named " + name);
        }
        return statement;
    }

    /** The names of the statements, in the order of the file. */
    public String[] getNames() {
        return (String[]) names.toArray(new String[names.size()]);
    }
}
