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
 * A body that is not taken (note WEB-3, 5): too long, or not as a
 * form that sends files is written.
 */
public class RefusedBody extends Exception {

    private int status;

    /**
     * @param status 413 for too long, 400 for what cannot be read
     * @param why for the log
     */
    public RefusedBody(int status, String why) {
        super(why);
        this.status = status;
    }

    /** The status to answer with: 413 or 400. */
    public int getStatus() {
        return status;
    }
}
