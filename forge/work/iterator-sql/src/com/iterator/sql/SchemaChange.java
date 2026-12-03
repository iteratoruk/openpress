/*
 * iterator-sql: statements of SQL, written by hand, bound to objects.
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
package com.iterator.sql;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

/**
 * One alteration to the tables of a database: a number, a name and
 * the statements that make it (note doc/sql-6.txt).
 */
public class SchemaChange {

    private int number;
    private String name;
    private StatementFile statements;

    public SchemaChange(int number, String name, StatementFile statements) {
        this.number = number;
        this.name = name;
        this.statements = statements;
    }

    /**
     * The change kept in a file beside a class, the file being named
     * by the number in three digits and the name: "001-works.sql".
     *
     * @exception IllegalArgumentException if the file is not named
     *            so, is not there, or has a mistake in it
     */
    public static SchemaChange beside(Class owner, String file) {
        if (file.length() < 9 || file.charAt(3) != '-'
                || !file.endsWith(".sql")) {
            throw misnamed(file);
        }
        int number;
        try {
            number = Integer.parseInt(file.substring(0, 3));
        } catch (NumberFormatException e) {
            throw misnamed(file);
        }
        String name = file.substring(4, file.length() - 4);
        InputStream in = owner.getResourceAsStream(file);
        if (in == null) {
            throw new IllegalArgumentException("the change " + file
                    + " is not beside " + owner.getName());
        }
        try {
            try {
                return new SchemaChange(number, name,
                        new StatementFile(new InputStreamReader(in)));
            } finally {
                in.close();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException(file + ": " + e);
        }
    }

    private static IllegalArgumentException misnamed(String file) {
        return new IllegalArgumentException("the file of a change is named"
                + " like 001-works.sql, not " + file);
    }

    public int getNumber() {
        return number;
    }

    public String getName() {
        return name;
    }

    public StatementFile getStatements() {
        return statements;
    }

    /** As it is written in messages: "change 2 (keywords)". */
    public String toString() {
        return "change " + number + " (" + name + ")";
    }
}
