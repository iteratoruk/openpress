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
package com.iterator.commons.convert;

import java.math.BigDecimal;
import java.util.Date;
import java.util.TimeZone;

import junit.framework.TestCase;

public class ConverterRegistryTest extends TestCase {

    public ConverterRegistryTest(String name) {
        super(name);
    }

    public void testTextOfAWholeNumberBecomesAnInteger()
            throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(new Integer(42), registry.fromText("42", Integer.class));
    }

    public void testAnIntegerBecomesItsText() {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals("42", registry.toText(new Integer(42)));
    }

    public void testTextThatIsNotAWholeNumberIsRefused() {
        ConverterRegistry registry = new ConverterRegistry();

        try {
            registry.fromText("forty-two", Integer.class);
            fail("forty-two was accepted as an Integer");
        } catch (ConversionException refused) {
            assertEquals("forty-two", refused.getText());
            assertEquals(Integer.class, refused.getType());
        }
    }

    /** A type of our own, as a journal's ISSN might be. */
    private static class Issn {
        String digits;

        Issn(String digits) {
            this.digits = digits;
        }
    }

    public void testAConverterCanBeRegisteredForATypeOfOurOwn()
            throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();
        registry.register(Issn.class, new Converter() {
            public Object fromText(String text) {
                return new Issn(text);
            }
            public String toText(Object value) {
                return ((Issn) value).digits;
            }
        });

        Issn issn = (Issn) registry.fromText("0028-0836", Issn.class);

        assertEquals("0028-0836", issn.digits);
        assertEquals("0028-0836", registry.toText(issn));
    }

    public void testATypeWithNoConverterIsAProgrammingError()
            throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        try {
            registry.fromText("0028-0836", Issn.class);
            fail("a type with no converter was accepted");
        } catch (IllegalArgumentException expected) {
            assert(expected.getMessage().indexOf(Issn.class.getName()) >= 0);
        }
    }

    public void testBlankTextIsAnAbsentValue() throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(null, registry.fromText("", Integer.class));
    }

    public void testAnAbsentValueBecomesBlankText() {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals("", registry.toText(null));
    }

    public void testSurroundingBlanksAreStripped() throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(new Integer(42), registry.fromText(" 42 ", Integer.class));
    }

    public void testTextOfNothingButBlanksIsAnAbsentValue()
            throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(null, registry.fromText("   ", Integer.class));
    }

    public void testAStringIsKeptAsItWasWritten() throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(" Hello ", registry.fromText(" Hello ", String.class));
        assertEquals(" Hello ", registry.toText(" Hello "));
    }

    public void testAnEmptyStringIsAnAbsentValueLikeAnyOther()
            throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(null, registry.fromText("", String.class));
    }

    public void testMissingTextIsAnAbsentValue() throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(null, registry.fromText(null, Integer.class));
    }

    public void testTextOfALargeWholeNumberBecomesALong()
            throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(new Long(9000000000L),
                     registry.fromText("9000000000", Long.class));
        assertEquals("9000000000", registry.toText(new Long(9000000000L)));
    }

    public void testTextThatIsNotAWholeNumberIsRefusedAsALong() {
        ConverterRegistry registry = new ConverterRegistry();

        try {
            registry.fromText("9 billion", Long.class);
            fail("9 billion was accepted as a Long");
        } catch (ConversionException refused) {
            assertEquals("9 billion", refused.getText());
            assertEquals(Long.class, refused.getType());
        }
    }

    public void testTrueAndFalseAreTheTextOfABoolean()
            throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(Boolean.TRUE, registry.fromText("true", Boolean.class));
        assertEquals(Boolean.FALSE, registry.fromText("false", Boolean.class));
        assertEquals("true", registry.toText(Boolean.TRUE));
        assertEquals("false", registry.toText(Boolean.FALSE));
    }

    public void testAnyOtherTextIsRefusedAsABoolean() {
        ConverterRegistry registry = new ConverterRegistry();
        String[] others = { "yes", "on", "1", "TRUE", "False" };

        for (int i = 0; i < others.length; i++) {
            try {
                registry.fromText(others[i], Boolean.class);
                fail(others[i] + " was accepted as a Boolean");
            } catch (ConversionException refused) {
                assertEquals(others[i], refused.getText());
                assertEquals(Boolean.class, refused.getType());
            }
        }
    }

    public void testADecimalNumberKeepsEveryDigitItWasWrittenWith()
            throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(new BigDecimal("10.50"),
                     registry.fromText("10.50", BigDecimal.class));
        assertEquals("10.50", registry.toText(new BigDecimal("10.50")));
    }

    public void testTextThatIsNotADecimalNumberIsRefused() {
        ConverterRegistry registry = new ConverterRegistry();
        String[] others = { "ten", "10,50", "1e3" };

        for (int i = 0; i < others.length; i++) {
            try {
                registry.fromText(others[i], BigDecimal.class);
                fail(others[i] + " was accepted as a BigDecimal");
            } catch (ConversionException refused) {
                assertEquals(others[i], refused.getText());
                assertEquals(BigDecimal.class, refused.getType());
            }
        }
    }

    public void testAPrimitiveTypeTakesTheValueOfItsWrapper()
            throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(new Integer(42), registry.fromText("42", Integer.TYPE));
        assertEquals(new Long(42), registry.fromText("42", Long.TYPE));
        assertEquals(Boolean.TRUE, registry.fromText("true", Boolean.TYPE));
    }

    public void testBlankTextIsRefusedForAPrimitiveType() {
        ConverterRegistry registry = new ConverterRegistry();
        String[] blanks = { "", "   " };

        for (int i = 0; i < blanks.length; i++) {
            try {
                registry.fromText(blanks[i], Integer.TYPE);
                fail("blank text was accepted as an int");
            } catch (ConversionException refused) {
                assertEquals(Integer.TYPE, refused.getType());
            }
        }
    }

    public void testMissingTextIsRefusedForAPrimitiveType() {
        ConverterRegistry registry = new ConverterRegistry();

        try {
            registry.fromText(null, Boolean.TYPE);
            fail("missing text was accepted as a boolean");
        } catch (ConversionException refused) {
            assertEquals(Boolean.TYPE, refused.getType());
        }
    }

    /** Midnight at Greenwich on 31 January 2000. */
    private static final Date LAST_OF_JANUARY = new Date(949276800000L);

    public void testADateIsWrittenYearMonthDay() throws ConversionException {
        ConverterRegistry registry = new ConverterRegistry();

        assertEquals(LAST_OF_JANUARY,
                     registry.fromText("2000-01-31", Date.class));
        assertEquals("2000-01-31", registry.toText(LAST_OF_JANUARY));
    }

    public void testADateMeansTheSameWhereverTheMachineIs()
            throws ConversionException {
        TimeZone here = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        try {
            ConverterRegistry registry = new ConverterRegistry();

            assertEquals(LAST_OF_JANUARY,
                         registry.fromText("2000-01-31", Date.class));
            assertEquals("2000-01-31", registry.toText(LAST_OF_JANUARY));
        } finally {
            TimeZone.setDefault(here);
        }
    }

    public void testTextThatIsNotADayOfTheCalendarIsRefused() {
        ConverterRegistry registry = new ConverterRegistry();
        String[] others = { "tomorrow", "31/01/2000", "2000-02-30",
                            "2000-1-5", "2000-01-31 12:00" };

        for (int i = 0; i < others.length; i++) {
            try {
                registry.fromText(others[i], Date.class);
                fail(others[i] + " was accepted as a Date");
            } catch (ConversionException refused) {
                assertEquals(others[i], refused.getText());
                assertEquals(Date.class, refused.getType());
            }
        }
    }

    public void testTheRegistrySaysWhichTypesItHasConvertersFor() {
        ConverterRegistry registry = new ConverterRegistry();

        assert(registry.hasConverterFor(Integer.class));
        assert(registry.hasConverterFor(Integer.TYPE));
        assert(!registry.hasConverterFor(Issn.class));
    }
}
