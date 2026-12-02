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

import java.util.ArrayList;
import java.util.List;

/**
 * A statement as its author wrote it, with a name at each place where
 * a value is to go, and the same statement as JDBC wants it.
 */
public class StatementText {

    private String jdbcText;
    private String[] parameterNames;

    /**
     * @param written the statement, with parameters written ":name"
     */
    public StatementText(String written) {
        StringBuffer jdbc = new StringBuffer(written.length());
        List names = new ArrayList();
        boolean quoted = false;
        int at = 0;
        while (at < written.length()) {
            char c = written.charAt(at);
            if (c == '\'') {
                // A quotation mark doubled inside a string closes it and
                // opens it again at once, which comes to the same thing.
                quoted = !quoted;
            }
            if (!quoted && c == ':' && follows(written, at, ':')) {
                jdbc.append("::");
                at = at + 2;
            } else if (!quoted && c == ':' && at + 1 < written.length()
                    && Character.isLetter(written.charAt(at + 1))) {
                int end = endOfPath(written, at + 1);
                names.add(written.substring(at + 1, end));
                jdbc.append('?');
                at = end;
            } else {
                jdbc.append(c);
                at++;
            }
        }
        jdbcText = jdbc.toString();
        parameterNames = (String[]) names.toArray(new String[names.size()]);
    }

    private static boolean follows(String written, int at, char c) {
        return at + 1 < written.length() && written.charAt(at + 1) == c;
    }

    /**
     * Where the path that starts at a letter stops: after a name, any
     * subscript, and any full stop that has a further name behind it.
     */
    private static int endOfPath(String written, int start) {
        int end = start;
        while (true) {
            while (end < written.length() && inName(written.charAt(end))) {
                end++;
            }
            end = endOfSubscript(written, end);
            if (end + 1 < written.length() && written.charAt(end) == '.'
                    && Character.isLetter(written.charAt(end + 1))) {
                end++;
            } else {
                return end;
            }
        }
    }

    /** Past the subscript that starts here, if one does. */
    private static int endOfSubscript(String written, int start) {
        if (start >= written.length() || written.charAt(start) != '[') {
            return start;
        }
        int end = start + 1;
        while (end < written.length()
                && Character.isDigit(written.charAt(end))) {
            end++;
        }
        if (end > start + 1 && end < written.length()
                && written.charAt(end) == ']') {
            return end + 1;
        }
        return start;
    }

    private static boolean inName(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    /** The statement with a question mark at the place of each parameter. */
    public String getJdbcText() {
        return jdbcText;
    }

    /** The names of the parameters, one for each place, in order. */
    public String[] getParameterNames() {
        return (String[]) parameterNames.clone();
    }
}
