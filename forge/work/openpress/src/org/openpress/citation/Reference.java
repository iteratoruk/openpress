/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 The Open Press Project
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
package org.openpress.citation;

/**
 * An entry that a revision of a paper cites, as a page shows it (note
 * doc/citation-2.txt, CITE-2, 6.1).
 */
public class Reference {

    private BibtexEntry entry;
    private String html;

    Reference(BibtexEntry entry, String html) {
        this.entry = entry;
        this.html = html;
    }

    /** The key by which the paper cites it. */
    public String getKey() {
        return entry.getKey();
    }

    /** The reference in words, as HTML with everything escaped. */
    public String getHtml() {
        return html;
    }

    /**
     * The handle its field "handle" gives, out of TeX and without
     * the space around it, or null if it gives none (note
     * doc/citation-3.txt, CITE-3, 3.2).
     */
    public String getHandle() {
        String handle = entry.get("handle");
        if (handle != null) {
            handle = Tex.plain(handle).trim();
        }
        return handle == null || handle.length() == 0 ? null : handle;
    }
}
