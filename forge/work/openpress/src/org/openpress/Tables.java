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
package org.openpress;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

import com.iterator.sql.SchemaChange;
import com.iterator.sql.StatementFile;

import org.openpress.account.Accounts;
import org.openpress.assertion.Assertions;
import org.openpress.citation.Citations;
import org.openpress.identity.Identities;
import org.openpress.journal.Journals;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Works;

/**
 * The tables of Open Press: the numbered changes that make and
 * alter them, for the migrator of its database (series
 * "openpress").  Each change is a file beside the classes it is
 * for.  A new change is added at the end.
 */
public final class Tables {

    private Tables() {
    }

    public static SchemaChange[] changes() {
        return new SchemaChange[] {
            SchemaChange.beside(Works.class, "001-works.sql"),
            SchemaChange.beside(Accounts.class, "002-accounts.sql"),
            SchemaChange.beside(Accounts.class, "003-sign-in.sql"),
            SchemaChange.beside(Accounts.class, "004-password-reset.sql"),
            SchemaChange.beside(Journals.class, "005-journals.sql"),
            SchemaChange.beside(Typesettings.class, "006-typesetting.sql"),
            SchemaChange.beside(Journals.class, "007-reviews.sql"),
            SchemaChange.beside(Assertions.class, "008-assertions.sql"),
            SchemaChange.beside(Journals.class, "009-reviews-returned.sql"),
            SchemaChange.beside(Journals.class, "010-decisions.sql"),
            SchemaChange.beside(Journals.class, "011-replies.sql"),
            SchemaChange.beside(Journals.class, "012-passings.sql"),
            SchemaChange.beside(Journals.class, "013-issues.sql"),
            SchemaChange.beside(Journals.class, "014-corrections.sql"),
            SchemaChange.beside(Journals.class, "015-withdrawals.sql"),
            SchemaChange.beside(Journals.class, "016-retractions.sql"),
            SchemaChange.beside(Journals.class, "017-withholdings.sql"),
            SchemaChange.beside(Citations.class, "018-citations.sql"),
            SchemaChange.beside(Identities.class, "019-identity.sql"),
            SchemaChange.beside(Identities.class,
                                "020-proposals-claims.sql"),
            SchemaChange.beside(Identities.class, "021-objections.sql"),
            SchemaChange.beside(Identities.class, "022-same-person.sql"),
            SchemaChange.beside(Identities.class, "023-sameness.sql"),
        };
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
