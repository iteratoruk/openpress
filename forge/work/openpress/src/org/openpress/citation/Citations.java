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

import java.util.List;

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.StatementFile;

import org.openpress.Tables;

/**
 * The citations between works held here (note doc/citation-3.txt,
 * CITE-3).
 */
public class Citations {

    private Database database;

    public Citations(Database database) {
        this.database = database;
    }

    public static StatementFile statements() {
        return Tables.file(Citations.class, "citations.sql");
    }

    /**
     * Records the handles that the references of a typesetting name
     * (3), in the transaction of the caller.
     *
     * @param references the references kept of the typesetting, each
     *                   a Reference, in order
     */
    public static void record(DatabaseSession session, int typesettingNo,
                              List references) {
        for (int i = 0; i < references.size(); i++) {
            String handle = ((Reference) references.get(i)).getHandle();
            if (handle != null) {
                CitedHandle cited = new CitedHandle();
                cited.setTypesettingNo(typesettingNo);
                cited.setPlace(i + 1);
                cited.setHandle(handle);
                session.update("citedHandle.insert", cited);
            }
        }
    }

    /**
     * The citations of a work by published articles, each a Citation,
     * the first published first (4, 5.1, 5.2).
     */
    public List citedBy(final int workNo) {
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                Citation asked = new Citation();
                asked.setCitedWorkNo(workNo);
                return session.query("citation.ofCited", asked,
                                     Citation.class);
            }
        });
    }
}
