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
 * A component that answers requests.  It may be asked by many
 * threads at once, so what it keeps between requests must be safe
 * to share.
 */
public interface Action {

    /**
     * Answers a request.
     *
     * @return the whole response; never null
     * @exception Exception if it cannot answer; the reader is told
     *            that something went wrong and the exception is
     *            written to the log
     */
    Response answer(Request request) throws Exception;
}
