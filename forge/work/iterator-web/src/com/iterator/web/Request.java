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

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * What was asked: a method, a path, parameters, and the identifier
 * the request was given as it arrived.  A request is never changed.
 */
public class Request {

    private String identifier;
    private String method;
    private String path;
    private Map parameters;

    /**
     * @param parameters texts by name; null for none
     */
    public Request(String identifier, String method, String path,
                   Map parameters) {
        this.identifier = identifier;
        this.method = method;
        this.path = path;
        Map own = new HashMap();
        if (parameters != null) {
            own.putAll(parameters);
        }
        this.parameters = Collections.unmodifiableMap(own);
    }

    /**
     * This request with more parameters, each taking the place of
     * one of the same name.
     */
    public Request with(Map more) {
        Map all = new HashMap(parameters);
        all.putAll(more);
        return new Request(identifier, method, path, all);
    }

    public String getIdentifier() {
        return identifier;
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    /** The text of a parameter, or null if it was not sent. */
    public String getParameter(String name) {
        return (String) parameters.get(name);
    }

    /** Every parameter, text by name; it cannot be changed. */
    public Map getParameters() {
        return parameters;
    }
}
