/*
 * iterator-commons: logging, I/O, string and type conversion, configuration.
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
package com.iterator.commons;

import junit.framework.TestCase;

public class StringUtilTest extends TestCase {

    public StringUtilTest(String name) {
        super(name);
    }

    public void testSplitsAPropertyPathAtEachDot() {
        String[] parts = StringUtil.split("author.1.surname", '.');

        assertEquals(3, parts.length);
        assertEquals("author", parts[0]);
        assertEquals("1", parts[1]);
        assertEquals("surname", parts[2]);
    }

    public void testAdjacentSeparatorsEncloseAnEmptyPiece() {
        String[] parts = StringUtil.split("a..b", '.');

        assertEquals(3, parts.length);
        assertEquals("a", parts[0]);
        assertEquals("", parts[1]);
        assertEquals("b", parts[2]);
    }

    public void testTextWithoutTheSeparatorIsOnePiece() {
        String[] parts = StringUtil.split("surname", '.');

        assertEquals(1, parts.length);
        assertEquals("surname", parts[0]);
    }

    public void testFoldsWordsIntoLinesNoLongerThanTheWidth() {
        assertEquals("The railway mania\nof 1845 is usually\ntold as a story of\nfolly.",
                     StringUtil.fold("The railway mania of 1845 is usually told"
                                     + " as a story of folly.", 18));
    }

    public void testFoldingTakesNoNoticeOfHowTheTextWasBroken() {
        assertEquals("one two\nthree",
                     StringUtil.fold("  one\r\ntwo \t three  ", 7));
    }

    public void testFoldingKeepsParagraphsApartByOneEmptyLine() {
        assertEquals("one two\n\nthree",
                     StringUtil.fold("one\ntwo\n\n \n\nthree\n\n", 10));
    }

    public void testAWordLongerThanTheWidthHasALineToItself() {
        assertEquals("see\nhttp://example.org/a/long/address\nfor it",
                     StringUtil.fold("see http://example.org/a/long/address"
                                     + " for it", 10));
    }

    public void testFoldingNothingGivesNothing() {
        assertEquals("", StringUtil.fold("", 72));
        assertEquals("", StringUtil.fold(" \n ", 72));
    }
}
