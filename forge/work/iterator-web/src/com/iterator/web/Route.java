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

import java.util.HashMap;
import java.util.Map;

import com.iterator.commons.StringUtil;

/**
 * One line of the dispatcher's table: a method, a pattern for the
 * path, and the action that answers.  In a pattern a part written
 * ":name" matches any one part:
 *
 * <pre>
 *     new Route("GET", "/works/:prefix/:number", showWork)
 * </pre>
 */
public class Route {

    private String method;
    private String pattern;
    private String[] parts;
    private Action action;

    /**
     * @exception IllegalArgumentException if the pattern does not
     *            begin with a stroke or has a part that is a colon
     *            and no name
     */
    public Route(String method, String pattern, Action action) {
        if (!pattern.startsWith("/")) {
            throw new IllegalArgumentException("the pattern " + pattern
                    + " does not begin with /");
        }
        this.method = method;
        this.pattern = pattern;
        this.parts = StringUtil.split(pattern, '/');
        for (int i = 0; i < parts.length; i++) {
            if (":".equals(parts[i])) {
                throw new IllegalArgumentException("the pattern "
                        + pattern + " has a part with no name");
            }
        }
        this.action = action;
    }

    /**
     * The named parts of a path that matches the pattern, text by
     * name, or null if the path does not match.
     */
    Map match(String path) {
        String[] given = StringUtil.split(path, '/');
        if (given.length != parts.length) {
            return null;
        }
        Map named = new HashMap();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].startsWith(":")) {
                if (given[i].length() == 0) {
                    return null;
                }
                named.put(parts[i].substring(1), given[i]);
            } else if (!parts[i].equals(given[i])) {
                return null;
            }
        }
        return named;
    }

    public String getMethod() {
        return method;
    }

    public String getPattern() {
        return pattern;
    }

    public Action getAction() {
        return action;
    }
}
