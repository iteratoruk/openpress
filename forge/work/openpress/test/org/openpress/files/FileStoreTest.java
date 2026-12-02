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
package org.openpress.files;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Reader;

import junit.framework.TestCase;

/**
 * Section numbers are those of the note doc/works.txt.
 */
public class FileStoreTest extends TestCase {

    private File root;
    private File outside;
    private FileStore store;

    public FileStoreTest(String name) {
        super(name);
    }

    protected void setUp() {
        long now = System.currentTimeMillis();
        root = new File("/tmp/file-store-test-" + now);
        outside = new File("/tmp/file-store-test-" + now + "-outside");
        outside.mkdir();
        store = new FileStore(root);
    }

    protected void tearDown() {
        remove(root);
        remove(outside);
    }

    private static void remove(File file) {
        String[] within = file.list();
        for (int i = 0; within != null && i < within.length; i++) {
            remove(new File(file, within[i]));
        }
        file.delete();
    }

    /** A file outside the store, holding that text. */
    private File written(String name, String text) {
        try {
            File file = new File(outside, name);
            FileWriter writer = new FileWriter(file);
            writer.write(text);
            writer.close();
            return file;
        } catch (IOException e) {
            throw new RuntimeException(e.toString());
        }
    }

    private static String read(File file) {
        try {
            Reader in = new FileReader(file);
            StringBuffer text = new StringBuffer();
            for (int c = in.read(); c >= 0; c = in.read()) {
                text.append((char) c);
            }
            in.close();
            return text.toString();
        } catch (IOException e) {
            throw new RuntimeException(e.toString());
        }
    }

    /** 5.1, 5.3 */
    public void testAFileIsStoredAndItsLengthAndDigestGiven() {
        StoredFile stored = store.store("works/0042/3/paper.tex",
                                        written("upload1", "abc"));

        assertEquals("works/0042/3/paper.tex", stored.getPath());
        assertEquals(3, stored.getLength());
        // The digest of "abc" given in the standard, FIPS 180-1.
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d",
                     stored.getSha1());
        assertEquals("abc",
                     read(new File(root, "works/0042/3/paper.tex")));
        assertEquals("abc", read(store.file("works/0042/3/paper.tex")));
    }

    /** 5.3 */
    public void testALongFileIsStoredWhole() {
        StringBuffer text = new StringBuffer();
        for (int i = 0; i < 20000; i++) {
            text.append("line ").append(i).append('\n');
        }

        StoredFile stored = store.store("works/0001/1/long.tex",
                                        written("upload", text.toString()));

        assertEquals(text.length(), stored.getLength());
        assertEquals(text.toString(), read(store.file(stored.getPath())));
        assertEquals(40, stored.getSha1().length());
    }

    /** 5.4 */
    public void testAFileIsNeverWrittenOver() {
        store.store("works/0042/3/paper.tex", written("first", "first"));
        try {
            store.store("works/0042/3/paper.tex", written("second", "second"));
            fail("stored");
        } catch (FileStoreException e) {
            assertEquals("works/0042/3/paper.tex is in the file store"
                         + " already", e.getMessage());
        }
        assertEquals("first", read(store.file("works/0042/3/paper.tex")));
    }

    /** 5.4 */
    public void testNothingIsLeftBesideAStoredFile() {
        store.store("works/0042/3/paper.tex", written("upload", "abc"));

        String[] there = new File(root, "works/0042/3").list();
        assertEquals(1, there.length);
        assertEquals("paper.tex", there[0]);
    }

    /** 5.2 */
    public void testANameIsOfPlainPartsOnly() {
        String[] good = {"paper.tex", "figures/fig-1.eps", "a/b/c_d.bib",
                         "works/0042/3/Paper.TEX", "x"};
        for (int i = 0; i < good.length; i++) {
            assert(good[i], FileStore.isName(good[i]));
        }
        String[] bad = {"", "/etc/passwd", "../x", "a/../b", "a//b", "a/",
                        ".profile", "a/.hidden", "my paper.tex", "a\\b",
                        "caf\u00e9.tex", "a;b", "a/./b", "."};
        for (int i = 0; i < bad.length; i++) {
            assert(bad[i], !FileStore.isName(bad[i]));
            try {
                store.store(bad[i], written("upload", "abc"));
                fail("stored " + bad[i]);
            } catch (FileStoreException e) {
                assertEquals("\"" + bad[i] + "\" cannot be the name of a"
                             + " file in the file store", e.getMessage());
            }
        }
    }

    /** 5.5 */
    public void testAFileThatCannotBeReadIsNotStored() {
        try {
            store.store("works/0042/3/paper.tex",
                        new File(outside, "never-written"));
            fail("stored");
        } catch (FileStoreException e) {
            assert(e.getMessage(), e.getMessage().startsWith(
                    "works/0042/3/paper.tex could not be stored: "));
        }
        assert(!store.file("works/0042/3/paper.tex").exists());
        String[] there = new File(root, "works/0042/3").list();
        assert(there == null || there.length == 0);
    }

    /** 5.5 */
    public void testWhatNoRevisionOwnsCanBeClearedAway() {
        store.store("works/0042/3/paper.tex", written("a", "abc"));
        store.store("works/0042/3/figures/one.eps", written("b", "abc"));
        store.store("works/0042/2/paper.tex", written("c", "abc"));

        store.discard("works/0042/3");

        assert(!new File(root, "works/0042/3").exists());
        assert(store.file("works/0042/2/paper.tex").exists());
        // What is not there needs no clearing.
        store.discard("works/0042/9");
    }
}
