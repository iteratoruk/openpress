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

/**
 * Where sessions are kept.  The dispatcher is given one; an action
 * has no need of it and asks the request for its session.
 */
public interface Sessions {

    /**
     * The session of an identifier, or null if there is none or it
     * has ended.
     */
    Session find(String identifier);

    /** A new session, with a new identifier.  It is not yet kept. */
    Session begin();

    /**
     * Keeps what was done to a session: a new one is recorded, a
     * changed one is recorded again, an ended one is removed.
     */
    void store(Session session);
}
