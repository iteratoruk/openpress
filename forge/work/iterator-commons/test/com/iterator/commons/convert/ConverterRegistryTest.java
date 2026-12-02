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
}
