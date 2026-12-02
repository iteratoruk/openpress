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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.iterator.commons.convert.ConverterRegistry;

import junit.framework.TestCase;

/**
 * The requirements of doc/binding-2.txt, by section number.
 */
public class PathTest extends TestCase {

    private Binder binder;
    private Manuscript manuscript;
    private Map texts;

    public PathTest(String name) {
        super(name);
    }

    protected void setUp() {
        binder = new Binder(new ConverterRegistry());
        manuscript = new Manuscript();
        texts = new HashMap();
    }

    /** 3.2, 3.4 */
    public void testAPathLeadsThroughANestedBean() {
        manuscript.setCorresponding(new Author());
        texts.put("corresponding.surname", "Fenwick");

        List refusals = binder.bind(manuscript, texts);

        assert(refusals.isEmpty());
        assertEquals("Fenwick", manuscript.getCorresponding().getSurname());
    }

    /** 3.6 */
    public void testAnAbsentNestedBeanIsCreated() {
        texts.put("corresponding.surname", "Fenwick");

        List refusals = binder.bind(manuscript, texts);

        assert(refusals.isEmpty());
        assertEquals("Fenwick", manuscript.getCorresponding().getSurname());
    }

    /** 3.11 */
    public void testANestedBeanThatCannotBeCreatedIsAMistakeInTheProgram() {
        texts.put("journal.name", "Annalen der Physik");

        try {
            binder.bind(manuscript, texts);
            fail("a Journal was made from nothing");
        } catch (IllegalArgumentException expected) {
            assert(expected.getMessage().indexOf("Journal") >= 0);
        }
    }

    /** 3.3, 3.4 */
    public void testAPathLeadsThroughAMemberOfAnIndexedProperty()
            throws Exception {
        manuscript.setAuthor(0, new Author());
        manuscript.setAuthor(1, new Author());
        texts.put("author[1].surname", "Fenwick");

        List refusals = binder.bind(manuscript, texts);

        assert(refusals.isEmpty());
        assertEquals("Fenwick", manuscript.getAuthor(1).getSurname());
        assertEquals(null, manuscript.getAuthor(0).getSurname());
    }

    /** 3.7 */
    public void testAbsentMembersAreCreated() {
        texts.put("author[0].surname", "Fenwick");
        texts.put("author[1].surname", "Okafor");

        List refusals = binder.bind(manuscript, texts);

        assert(refusals.isEmpty());
        assertEquals("Fenwick", manuscript.getAuthor(0).getSurname());
        assertEquals("Okafor", manuscript.getAuthor(1).getSurname());
    }

    /** 3.5 */
    public void testAPathEndingInANumberSetsTheMemberItself() {
        texts.put("keyword[0]", "Brownian motion");
        texts.put("keyword[1]", "kinetic theory");

        List refusals = binder.bind(manuscript, texts);

        assert(refusals.isEmpty());
        assertEquals("Brownian motion", manuscript.getKeyword(0));
        assertEquals("kinetic theory", manuscript.getKeyword(1));
    }

    /** 3.9 */
    public void testAPathThatCannotBeFollowedIsARefusal() {
        String[] paths = { "nobody.surname", "author.surname", "author",
                           "author.1.surname", "author[first].surname",
                           "author[-1].surname", "author[].surname",
                           "author[1.surname", "author1].surname",
                           "author[1]x.surname", "author[1][2].surname",
                           "[1].surname", "title[0]", "corresponding[0]",
                           "corresponding..surname",
                           "corresponding.surname.", ".title", "" };
        for (int i = 0; i < paths.length; i++) {
            texts.put(paths[i], "Fenwick");
        }
        texts.put("title", "On the Motion of Small Particles");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(paths.length, refusals.size());
        for (int i = 0; i < refusals.size(); i++) {
            Refusal refusal = (Refusal) refusals.get(i);
            assertEquals(refusal.getName(), Reason.NO_SUCH_PROPERTY,
                         refusal.getReason());
        }
        assertEquals("On the Motion of Small Particles", manuscript.getTitle());
    }

    /** 3.10, 3.8 */
    public void testAVetoOnTheWayIsARefusal() {
        texts.put("author[5].surname", "Fenwick");
        texts.put("author[0].surname", "Okafor");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(1, refusals.size());
        Refusal refusal = (Refusal) refusals.get(0);
        assertEquals("author[5].surname", refusal.getName());
        assertEquals(Reason.VETOED, refusal.getReason());
        assertEquals("Okafor", manuscript.getAuthor(0).getSurname());
    }

    /** 3.8, 3.4 */
    public void testARefusalAtTheEndOfAPathNamesTheWholePath() {
        texts.put("author[0].position", "first");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(1, refusals.size());
        Refusal refusal = (Refusal) refusals.get(0);
        assertEquals("author[0].position", refusal.getName());
        assertEquals("first", refusal.getText());
        assertEquals(Integer.TYPE, refusal.getType());
        assertEquals(Reason.NOT_A_VALUE, refusal.getReason());
    }

    /** 3.3, 3.7 */
    public void testAPropertyWhoseValueIsAnArrayIsSubscripted() {
        texts.put("editors[1].surname", "Fenwick");

        List refusals = binder.bind(manuscript, texts);

        assert(refusals.isEmpty());
        assertEquals(2, manuscript.getEditors().length);
        assertEquals(null, manuscript.getEditors()[0]);
        assertEquals("Fenwick", manuscript.getEditors()[1].getSurname());
    }

    /** 3.3 */
    public void testAMemberOfAListIsReached() {
        manuscript.getReferees().add(new Author());
        manuscript.getNotes().add("draft");
        texts.put("referees[0].surname", "Fenwick");
        texts.put("notes[0]", "final");

        List refusals = binder.bind(manuscript, texts);

        assert(refusals.isEmpty());
        Author referee = (Author) manuscript.getReferees().get(0);
        assertEquals("Fenwick", referee.getSurname());
        assertEquals("final", manuscript.getNotes().get(0));
    }

    /** 3.8 */
    public void testAListCannotSayWhatAnAbsentMemberWouldBe() {
        texts.put("referees[0].surname", "Fenwick");
        texts.put("notes[0]", "final");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(2, refusals.size());
        for (int i = 0; i < 2; i++) {
            assertEquals(Reason.NO_SUCH_PROPERTY,
                         ((Refusal) refusals.get(i)).getReason());
        }
        assert(manuscript.getReferees().isEmpty());
        assert(manuscript.getNotes().isEmpty());
    }

    /** 3.12 */
    public void testASubscriptBeyondTheCeilingIsARefusal() {
        texts.put("keyword[900000]", "Brownian motion");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(1, refusals.size());
        assertEquals(Reason.NO_SUCH_PROPERTY,
                     ((Refusal) refusals.get(0)).getReason());
        assertEquals(0, manuscript.getKeyword().length);
    }

    /** 3.12 */
    public void testTheCeilingCanBeMoved() {
        binder.setHighestSubscript(2);
        texts.put("keyword[2]", "Brownian motion");
        texts.put("keyword[3]", "kinetic theory");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(1, refusals.size());
        assertEquals("keyword[3]", ((Refusal) refusals.get(0)).getName());
        assertEquals(3, manuscript.getKeyword().length);
    }

    /** 3.14 */
    public void testWhatEveryObjectHasIsNotAProperty() {
        texts.put("class.componentType.name", "Fenwick");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(1, refusals.size());
        assertEquals(Reason.NO_SUCH_PROPERTY,
                     ((Refusal) refusals.get(0)).getReason());
    }

    /** 3.14 */
    public void testAPlainObjectHasNoProperties() {
        texts.put("attachment.name", "Fenwick");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(1, refusals.size());
        assertEquals(Reason.NO_SUCH_PROPERTY,
                     ((Refusal) refusals.get(0)).getReason());
    }
}
