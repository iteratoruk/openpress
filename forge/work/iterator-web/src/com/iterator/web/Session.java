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
 * The record that a run of requests comes from one browser.  The
 * browser knows it by its identifier, which nobody else must learn.
 * It holds a few texts by name, for what is passing: a notice for
 * the next page, the token of a form.  What matters is kept in
 * tables of its own.
 *
 * <pre>
 *     request.beginSession().put("notice", "Your paper was received.");
 *     ...
 *     Session session = request.getSession();   // null for most
 * </pre>
 *
 * What an action does to a session is kept when the action has
 * returned, and not if it fails.
 */
public class Session {

    private String identifier;
    private Map texts;
    private boolean isNew;
    private boolean changed = false;
    private boolean ended = false;

    /**
     * For what keeps sessions.
     *
     * @param texts the texts it holds, by name; the session takes
     *        the Map for its own
     * @param isNew whether it has still to be kept for the first
     *        time
     */
    Session(String identifier, Map texts, boolean isNew) {
        this.identifier = identifier;
        this.texts = texts;
        this.isNew = isNew;
    }

    public String getIdentifier() {
        return identifier;
    }

    /** The text of a name, or null if it holds none. */
    public String get(String name) {
        return (String) texts.get(name);
    }

    /** Holds a text under a name; no text (null) takes it out. */
    public void put(String name, String text) {
        if (text == null) {
            remove(name);
        } else if (!text.equals(texts.get(name))) {
            texts.put(name, text);
            changed = true;
        }
    }

    public void remove(String name) {
        if (texts.containsKey(name)) {
            texts.remove(name);
            changed = true;
        }
    }

    /**
     * Ends the session: the request has none from now on, and the
     * browser will be told to forget it.
     */
    public void end() {
        ended = true;
    }

    /** Whether it has still to be kept for the first time. */
    public boolean isNew() {
        return isNew;
    }

    /** Whether its texts are other than those that are kept. */
    public boolean isChanged() {
        return changed;
    }

    public boolean isEnded() {
        return ended;
    }

    /** Its texts by name, for keeping; they cannot be changed. */
    Map texts() {
        return Collections.unmodifiableMap(texts);
    }

    /** Told by what keeps sessions that it is now kept as it is. */
    void stored() {
        isNew = false;
        changed = false;
    }
}
