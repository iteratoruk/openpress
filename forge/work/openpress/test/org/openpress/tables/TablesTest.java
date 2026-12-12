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

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import junit.framework.TestCase;

import com.iterator.sql.SchemaChange;

/**
 * Where the tables are made (note doc/tables.txt, TABLES-1).  The
 * test reads the source of the module, not the classes.
 */
public class TablesTest extends TestCase {

    public TablesTest(String name) {
        super(name);
    }

    private File source() {
        return new File(System.getProperty("module.directory"),
                        "src/org/openpress");
    }

    /** Whether a file is named as a change is: "001-works.sql". */
    private static boolean change(String name) {
        return name.length() > 8 && name.endsWith(".sql")
                && Character.isDigit(name.charAt(0))
                && Character.isDigit(name.charAt(1))
                && Character.isDigit(name.charAt(2))
                && name.charAt(3) == '-';
    }

    /** The changes under a directory, as paths from it, in order. */
    private void changes(File directory, String path, List found) {
        String[] names = directory.list();
        assert("there is no directory " + directory, names != null);
        for (int i = 0; i < names.length; i++) {
            File file = new File(directory, names[i]);
            if (file.isDirectory()) {
                changes(file, path + names[i] + "/", found);
            } else if (change(names[i])) {
                found.add(path + names[i]);
            }
        }
    }

    private static String file(SchemaChange change) {
        String number = String.valueOf(1000 + change.getNumber());
        return number.substring(1) + "-" + change.getName() + ".sql";
    }

    /** 2.1, 2.2 */
    public void testEveryChangeIsAFileOfTheOneDirectory() {
        List found = new ArrayList();
        changes(source(), "", found);
        assert("no change was found", found.size() > 0);
        for (int i = 0; i < found.size(); i++) {
            String path = (String) found.get(i);
            assert(path + " is not in the directory tables",
                   path.startsWith("tables/")
                           && path.indexOf('/', 7) < 0);
        }
    }

    /** 2.3 */
    public void testTheListIsTheDirectoryInTheOrderOfTheNumbers() {
        List kept = new ArrayList();
        changes(new File(source(), "tables"), "", kept);
        Collections.sort(kept);
        SchemaChange[] listed = Tables.changes();
        for (int i = 0; i < listed.length && i < kept.size(); i++) {
            assertEquals(kept.get(i), file(listed[i]));
        }
        assertEquals(kept.size(), listed.length);
    }

    /** 2.4 */
    public void testTheChangesAreNumberedFromOneWithoutAGap() {
        SchemaChange[] listed = Tables.changes();
        for (int i = 0; i < listed.length; i++) {
            assertEquals(i + 1, listed[i].getNumber());
        }
    }
}
