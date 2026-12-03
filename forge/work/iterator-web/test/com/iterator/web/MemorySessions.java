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

/**
 * Sessions kept in a Map, with a count of what was asked of them.
 */
class MemorySessions implements Sessions {

    /** For each identifier kept, a Map of its texts. */
    Map kept = new HashMap();

    int finds = 0;
    int stores = 0;
    private int begun = 0;

    /** Keeps a session as if an earlier request had begun it. */
    void keep(String identifier, String name, String text) {
        Map texts = new HashMap();
        texts.put(name, text);
        kept.put(identifier, texts);
    }

    String text(String identifier, String name) {
        return (String) ((Map) kept.get(identifier)).get(name);
    }

    public Session find(String identifier) {
        finds++;
        Map texts = (Map) kept.get(identifier);
        if (texts == null) {
            return null;
        }
        return new Session(identifier, new HashMap(texts), false);
    }

    public Session begin() {
        begun++;
        return new Session("new" + begun, new HashMap(), true);
    }

    public void store(Session session) {
        stores++;
        if (session.isEnded()) {
            kept.remove(session.getIdentifier());
        } else {
            kept.put(session.getIdentifier(), new HashMap(session.texts()));
        }
        session.stored();
    }
}
