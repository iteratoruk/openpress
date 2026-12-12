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
 * How an application sets as a page of its own what the library has
 * to say when no action has a page to give (note WEB-5, 4).
 */
public interface NoticePage {

    /**
     * @param status HTTP's number
     * @param title a few words, plain text
     * @param sentence what there is to say, in HTML
     * @return the whole text of a page of HTML
     */
    String page(int status, String title, String sentence) throws Exception;
}
