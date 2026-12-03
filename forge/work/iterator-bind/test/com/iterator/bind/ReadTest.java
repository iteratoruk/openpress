/*
 * iterator-bind: binds text to the properties of beans.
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
package com.iterator.bind;

import junit.framework.TestCase;

import com.iterator.commons.convert.ConverterRegistry;

/**
 * Reading a value out of a bean by its path.  Section numbers are
 * those of the note doc/binding-3.txt.
 */
public class ReadTest extends TestCase {

    private Binder binder = new Binder(new ConverterRegistry());
    private Manuscript manuscript = new Manuscript();

    public ReadTest(String name) {
        super(name);
    }

    private Author author(String surname) {
        Author author = new Author();
        author.setSurname(surname);
        return author;
    }

    /** 2.1 */
    public void testAPropertyIsReadByName() throws Exception {
        manuscript.setTitle("On the Motion of Small Particles");
        manuscript.setPages(12);

        assertEquals("On the Motion of Small Particles",
                     binder.read(manuscript, "title"));
        assertEquals(new Integer(12), binder.read(manuscript, "pages"));
    }

    /** 2.2 */
    public void testAPathIsFollowedThroughBeansAndMembers() throws Exception {
        manuscript.setCorresponding(author("Fenwick"));
        manuscript.setAuthor(0, author("Fenwick"));
        manuscript.setAuthor(1, author("Okafor"));
        manuscript.setKeyword(new String[] { "diffusion", "kinetic theory" });
        manuscript.getReferees().add(author("Lindqvist"));

        assertEquals("Fenwick", binder.read(manuscript, "corresponding.surname"));
        assertEquals("Okafor", binder.read(manuscript, "author[1].surname"));
        assertEquals("kinetic theory", binder.read(manuscript, "keyword[1]"));
        assertEquals("Lindqvist", binder.read(manuscript, "referees[0].surname"));
    }

    /** 2.3 */
    public void testWhatIsAbsentOnTheWayIsAbsentAtTheEnd() {
        assertEquals(null, binder.read(manuscript, "corresponding.surname"));
        assertEquals(null, binder.read(manuscript, "author[3].surname"));
        assertEquals(null, binder.read(manuscript, "keyword[0]"));
        assertEquals(null, binder.read(manuscript, "editors[2].surname"));
        assertEquals(null, binder.read(manuscript, "referees[0]"));
    }

    /** 2.3 */
    public void testReadingCreatesNothing() {
        binder.read(manuscript, "corresponding.surname");
        binder.read(manuscript, "editors[2].surname");
        binder.read(manuscript, "keyword[4]");

        assertEquals(null, manuscript.getCorresponding());
        assertEquals(null, manuscript.getEditors());
        assertEquals(0, manuscript.getKeyword().length);
    }

    /** 2.4 */
    public void testAPathThatCannotBeFollowedIsAMistakeInTheProgram() {
        String[] paths = { "tittle", "title[0]", "author[x].surname",
                           "author.surname", "embargo", "keyword[900]",
                           "class", "" };
        for (int i = 0; i < paths.length; i++) {
            try {
                binder.read(manuscript, paths[i]);
                fail("read " + paths[i]);
            } catch (IllegalArgumentException mistake) {
                assert(mistake.getMessage(),
                       mistake.getMessage().indexOf(paths[i]) >= 0);
            }
        }
    }

    /** 2.5 */
    public void testAValueMayBeHadAsText() throws Exception {
        manuscript.setPages(12);
        manuscript.setReceived(new java.util.Date(949276800000L));
        manuscript.setAuthor(0, author("Fenwick"));

        assertEquals("12", binder.readText(manuscript, "pages"));
        assertEquals("2000-01-31", binder.readText(manuscript, "received"));
        assertEquals("Fenwick", binder.readText(manuscript, "author[0].surname"));
        assertEquals(null, binder.readText(manuscript, "title"));
    }

    /** 2.6 */
    public void testAValueInHandMayBeHadAsTextToo() {
        assertEquals("12", binder.toText(new Integer(12)));
        assertEquals("2000-01-31",
                     binder.toText(new java.util.Date(949276800000L)));
        assertEquals(null, binder.toText(null));
    }

    /** 2.7 */
    public void testAMapIsReadByTheNameOfItsEntry() {
        java.util.Map refusals = new java.util.HashMap();
        refusals.put("title", "A title is needed.");
        java.util.Map form = new java.util.HashMap();
        form.put("refusals", refusals);
        form.put("pages", new Integer(12));
        assertEquals("A title is needed.",
                     binder.read(form, "refusals.title"));
        assertEquals("12", binder.readText(form, "pages"));
        // Nothing under the name is an absent value, not a mistake:
        // a Map does not say beforehand what names it will hold.
        assert(binder.read(form, "refusals.abstract") == null);
        assert(binder.read(form, "nothing.at.all") == null);
        try {
            binder.read(form, "refusals[0]");
            fail("read a Map by number");
        } catch (IllegalArgumentException expected) {
        }
    }
}
