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

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.iterator.commons.convert.ConverterRegistry;

import junit.framework.TestCase;

/**
 * The requirements of doc/binding.txt, by section number.
 */
public class BinderTest extends TestCase {

    private Binder binder;
    private Manuscript manuscript;
    private Map texts;

    public BinderTest(String name) {
        super(name);
    }

    protected void setUp() {
        binder = new Binder(new ConverterRegistry());
        manuscript = new Manuscript();
        texts = new HashMap();
    }

    /** 3.1 */
    public void testSetsThePropertyOfTheGivenName() {
        texts.put("title", "On the Motion of Small Particles");

        binder.bind(manuscript, texts);

        assertEquals("On the Motion of Small Particles", manuscript.getTitle());
    }

    /** 3.2 */
    public void testTheTextBecomesAValueOfThePropertysType() {
        texts.put("pages", "12");
        texts.put("received", "2000-01-31");

        binder.bind(manuscript, texts);

        assertEquals(12, manuscript.getPages());
        assertEquals(new Date(949276800000L), manuscript.getReceived());
    }

    /** 3.3 */
    public void testAbsentTextEmptiesAPropertyOfAnObjectType() {
        manuscript.setTitle("Untitled");
        texts.put("title", "");

        binder.bind(manuscript, texts);

        assertEquals(null, manuscript.getTitle());
    }

    /** 3.4, 3.7 */
    public void testARefusedTextIsRecordedAndTheRestAreStillBound() {
        manuscript.setTitle("Untitled");
        texts.put("pages", "twelve");
        texts.put("title", "On the Motion of Small Particles");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(1, refusals.size());
        Refusal refusal = (Refusal) refusals.get(0);
        assertEquals("pages", refusal.getName());
        assertEquals("twelve", refusal.getText());
        assertEquals(0, manuscript.getPages());
        assertEquals("On the Motion of Small Particles", manuscript.getTitle());
    }

    /** 3.6 */
    public void testARefusalGivesTheTypeAsTheBeanDeclaresIt() {
        texts.put("pages", "twelve");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(Integer.TYPE, ((Refusal) refusals.get(0)).getType());
    }

    /** 3.5 */
    public void testAbsentTextForAPrimitivePropertyIsARefusal() {
        texts.put("pages", "  ");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(1, refusals.size());
        assertEquals("  ", ((Refusal) refusals.get(0)).getText());
    }

    /** 3.7 */
    public void testABindingWithNoRefusalsHasSucceeded() {
        texts.put("title", "On the Motion of Small Particles");
        texts.put("pages", "12");

        assert(binder.bind(manuscript, texts).isEmpty());
    }

    /** 3.11 */
    public void testAPropertyThatTextCannotBecomeIsARefusal() {
        Author fenwick = new Author();
        manuscript.setCorresponding(fenwick);
        texts.put("corresponding", "");
        texts.put("journal", "Annalen der Physik");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(2, refusals.size());
        for (int i = 0; i < 2; i++) {
            assertEquals(Reason.NO_CONVERTER,
                         ((Refusal) refusals.get(i)).getReason());
        }
        assert(manuscript.getCorresponding() == fenwick);
        assertEquals(null, manuscript.getJournal());
    }

    /** 3.9 */
    public void testANameThatMatchesNoPropertyIsARefusal() {
        texts.put("tittle", "On the Motion of Small Particles");
        texts.put("pages", "12");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(1, refusals.size());
        Refusal refusal = (Refusal) refusals.get(0);
        assertEquals("tittle", refusal.getName());
        assertEquals("On the Motion of Small Particles", refusal.getText());
        assertEquals(Reason.NO_SUCH_PROPERTY, refusal.getReason());
        assertEquals(12, manuscript.getPages());
    }

    /** 3.6 */
    public void testARefusedTextIsNotAValueOfTheType() {
        texts.put("pages", "twelve");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(Reason.NOT_A_VALUE, ((Refusal) refusals.get(0)).getReason());
    }

    /** 3.9 */
    public void testAPropertyThatCannotBeWrittenIsNoPropertyAtAll() {
        texts.put("reference", "MS-2");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(1, refusals.size());
        assertEquals(Reason.NO_SUCH_PROPERTY,
                     ((Refusal) refusals.get(0)).getReason());
    }

    /** 3.10 */
    public void testAValueTheBeanVetoesIsARefusal() {
        texts.put("pages", "-3");
        texts.put("title", "On the Motion of Small Particles");

        List refusals = binder.bind(manuscript, texts);

        assertEquals(1, refusals.size());
        Refusal refusal = (Refusal) refusals.get(0);
        assertEquals("pages", refusal.getName());
        assertEquals("-3", refusal.getText());
        assertEquals(Integer.TYPE, refusal.getType());
        assertEquals(Reason.VETOED, refusal.getReason());
        assertEquals(0, manuscript.getPages());
        assertEquals("On the Motion of Small Particles", manuscript.getTitle());
    }

    /** 3.8 */
    public void testAnyOtherFailureOfTheBeanStopsTheBinding() {
        texts.put("title", "Boom");

        try {
            binder.bind(manuscript, texts);
            fail("the bean's own failure was swallowed");
        } catch (IllegalStateException expected) {
            assertEquals("the bean is at fault", expected.getMessage());
        }
    }
}
