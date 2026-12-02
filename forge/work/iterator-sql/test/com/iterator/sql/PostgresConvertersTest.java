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

import java.sql.Timestamp;
import java.util.Date;

import junit.framework.TestCase;

import com.iterator.commons.convert.ConversionException;
import com.iterator.commons.convert.ConverterRegistry;

/**
 * The converters for what PostgreSQL writes.  Section numbers are
 * those of the note doc/sql-4.txt.
 */
public class PostgresConvertersTest extends TestCase {

    /** 31 January 2000, 12:34:56 at Greenwich. */
    private static final long NOON_ISH = 949322096000L;

    private ConverterRegistry registry = PostgresConverters.registry();

    public PostgresConvertersTest(String name) {
        super(name);
    }

    private void assertRefused(String text, Class type) {
        try {
            registry.fromText(text, type);
            fail("\"" + text + "\" was read as " + type.getName());
        } catch (ConversionException refused) {
        }
    }

    private long instant(String text) throws ConversionException {
        Timestamp read = (Timestamp) registry.fromText(text, Timestamp.class);
        // Whether getTime() counts the fraction of a second has not
        // been the same in every JDK; this is right either way.
        return read.getTime() / 1000 * 1000 + read.getNanos() / 1000000;
    }

    /** 2.2 */
    public void testTruthValuesAreAsPostgresWritesThem() throws Exception {
        assertEquals(Boolean.TRUE, registry.fromText("t", Boolean.class));
        assertEquals(Boolean.FALSE, registry.fromText("f", Boolean.TYPE));
        assertEquals("t", registry.toText(Boolean.TRUE));
        assertEquals("f", registry.toText(Boolean.FALSE));
        assertRefused("true", Boolean.class);
        assertRefused("T", Boolean.TYPE);
    }

    /** 2.3 */
    public void testAnInstantIsReadAsPostgresWritesADatetime()
            throws Exception {
        assertEquals(NOON_ISH, instant("2000-01-31 12:34:56+00"));
        assertEquals(NOON_ISH + 790, instant("2000-01-31 12:34:56.79+00"));
        assertEquals(NOON_ISH + 500, instant("2000-01-31 12:34:56.5+00"));
        assertEquals(962454896000L, instant("2000-07-01 12:34:56+00"));
    }

    /** 2.4 */
    public void testTheDifferenceFromGreenwichIsAllowedFor() throws Exception {
        assertEquals(NOON_ISH, instant("2000-01-31 13:34:56+01"));
        assertEquals(NOON_ISH, instant("2000-01-31 04:34:56-08"));
        assertEquals(NOON_ISH, instant("2000-01-31 18:04:56+05:30"));
        assertEquals(NOON_ISH, instant("2000-02-01 00:34:56+12"));
    }

    /** 2.3 */
    public void testWhatIsNotADatetimeIsRefused() {
        String[] texts = { "2000-01-31", "2000-01-31 12:34:56",
                           "2000-01-31 12:34+00", "2000-02-30 12:34:56+00",
                           "2000-01-31 25:34:56+00", "2000-01-31 12:34:56.+00",
                           "2000-01-31T12:34:56+00", "2000-01-31 12:34:56+0",
                           "2000-01-31 12:34:56+00:3", "31-01-2000 12:34:56+00",
                           "2000-01-31 12:34:56+00 BC", "yesterday" };
        for (int i = 0; i < texts.length; i++) {
            assertRefused(texts[i], Timestamp.class);
        }
    }

    /** 2.4 */
    public void testAnInstantIsWrittenAtGreenwich() {
        assertEquals("2000-01-31 12:34:56.780+00",
                     registry.toText(new Timestamp(NOON_ISH + 780)));
        assertEquals("2000-07-01 12:34:56.000+00",
                     registry.toText(new Timestamp(962454896000L)));
    }

    /** 2.1, 2.5 */
    public void testEverythingElseIsAsItWas() throws Exception {
        assertEquals(new Date(949276800000L),
                     registry.fromText("2000-01-31", Date.class));
        assertEquals(new Integer(12), registry.fromText(" 12 ", Integer.class));
    }
}
