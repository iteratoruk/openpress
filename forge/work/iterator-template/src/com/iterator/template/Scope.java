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

import java.util.Map;

import com.iterator.bind.Binder;

/**
 * The values a piece of a template can see: those given to the
 * template, and within a repetition the member it has reached.
 */
class Scope {

    private Map values;
    private Scope outer;
    private Binder binder;

    Scope(Map values, Scope outer, Binder binder) {
        this.values = values;
        this.outer = outer;
        this.binder = binder;
    }

    Binder getBinder() {
        return binder;
    }

    /**
     * What a name or a path leads to; null if the value is absent.
     *
     * @exception IllegalArgumentException if nothing was given under
     *            the name, or the path cannot be followed
     */
    Object value(String path) {
        int end = 0;
        while (end < path.length() && path.charAt(end) != '.'
                && path.charAt(end) != '[') {
            end++;
        }
        String name = path.substring(0, end);
        Object root = named(name);
        if (end == path.length()) {
            return root;
        }
        if (path.charAt(end) == '[') {
            throw new IllegalArgumentException(path + ": a subscript must"
                    + " follow the name of a property");
        }
        if (root == null) {
            return null;
        }
        try {
            return binder.read(root, path.substring(end + 1));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(path + ": " + e.getMessage());
        }
    }

    private Object named(String name) {
        for (Scope scope = this; scope != null; scope = scope.outer) {
            if (scope.values.containsKey(name)) {
                return scope.values.get(name);
            }
        }
        throw new IllegalArgumentException("there is no value named " + name);
    }

    /** A value as the text that is put into a page; "" if absent. */
    String text(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof String) {
            return (String) value;
        }
        return binder.toText(value);
    }
}
