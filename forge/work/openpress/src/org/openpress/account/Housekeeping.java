/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 Open Press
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
package org.openpress.account;

import java.util.HashMap;
import java.util.Map;

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.Work;

/**
 * Removes what only served a moment and is long past use:
 * registrations never confirmed, attempts to sign in and askings
 * for a new password (note doc/housekeeping.txt, HOUSE-1, 2).  For
 * cron:
 *
 * <pre>
 *     java com.iterator.container.Command WIRING-FILE housekeeping sweep
 * </pre>
 */
public class Housekeeping {

    private Database database;
    private String age;

    /**
     * @param daysKept how many days each is kept after it ran out or
     *        happened
     */
    public Housekeeping(Database database, int daysKept) {
        this.database = database;
        this.age = daysKept + " days";
    }

    /** Removes them, in one transaction. */
    public void sweep() {
        final Map asked = new HashMap();
        asked.put("age", age);
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                session.update("registration.sweep", asked);
                session.update("signIn.sweep", asked);
                session.update("reset.sweep", asked);
                return null;
            }
        });
    }
}
