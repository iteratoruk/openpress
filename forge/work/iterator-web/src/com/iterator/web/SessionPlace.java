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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Where the session of a request is, shared by the request and the
 * requests made from it.  The session is looked for when it is
 * first asked for and not before: a page that wants no session asks
 * nothing of the database.
 */
class SessionPlace {

    /** Null for a request made by hand. */
    private Sessions sessions;

    private boolean looked = false;
    private Session session;

    /** Sessions ended by renewing, for the dispatcher to remove. */
    private List left = new ArrayList();

    /** Told by the dispatcher where sessions are kept. */
    void keptIn(Sessions sessions) {
        this.sessions = sessions;
    }

    /**
     * @param identifier what the browser sent; null for nothing
     */
    Session find(String identifier) {
        if (!looked) {
            looked = true;
            if (sessions != null && identifier != null) {
                session = sessions.find(identifier);
            }
        }
        return session;
    }

    Session begin() {
        looked = true;
        if (sessions != null) {
            session = sessions.begin();
        } else {
            session = new Session("made-by-hand", new HashMap(), true);
        }
        return session;
    }

    /** The session the action had, ended or not; null for none. */
    /** Ends the session there is, if any, and begins another. */
    Session renew(String identifier) {
        Session old = find(identifier);
        if (old != null && !old.isEnded()) {
            old.end();
            left.add(old);
        }
        return begin();
    }

    Session used() {
        return session;
    }

    /** The sessions that renewing has ended. */
    List left() {
        return left;
    }
}
