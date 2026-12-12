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
package org.openpress.tables;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

import com.iterator.sql.SchemaChange;
import com.iterator.sql.StatementFile;

/**
 * The tables of Open Press: the numbered changes that make and
 * alter them, for the migrator of its database (series
 * "openpress"; note doc/tables.txt, TABLES-1).  Every change is a
 * file of this directory, and the directory listed by name is the
 * history of the database.  A new change takes the next number and
 * is added at the end of the list.
 */
public final class Tables {

    private Tables() {
    }

    public static SchemaChange[] changes() {
        return new SchemaChange[] {
            change("001-works.sql"),
            change("002-accounts.sql"),
            change("003-sign-in.sql"),
            change("004-password-reset.sql"),
            change("005-journals.sql"),
            change("006-typesetting.sql"),
            change("007-reviews.sql"),
            change("008-assertions.sql"),
            change("009-reviews-returned.sql"),
            change("010-decisions.sql"),
            change("011-replies.sql"),
            change("012-passings.sql"),
            change("013-issues.sql"),
            change("014-corrections.sql"),
            change("015-withdrawals.sql"),
            change("016-retractions.sql"),
            change("017-withholdings.sql"),
            change("018-citations.sql"),
            change("019-identity.sql"),
            change("020-proposals-claims.sql"),
            change("021-objections.sql"),
            change("022-same-person.sql"),
            change("023-sameness.sql"),
        };
    }

    private static SchemaChange change(String file) {
        return SchemaChange.beside(Tables.class, file);
    }

    /** A statement file that is kept beside a class. */
    public static StatementFile file(Class beside, String name) {
        InputStream in = beside.getResourceAsStream(name);
        if (in == null) {
            throw new IllegalStateException(name + " is not with the classes"
                                            + " of Open Press");
        }
        try {
            try {
                return new StatementFile(new InputStreamReader(in));
            } finally {
                in.close();
            }
        } catch (IOException e) {
            throw new IllegalStateException(name + ": " + e);
        }
    }
}
