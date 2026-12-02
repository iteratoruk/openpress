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
package com.iterator.commons.literal;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import junit.framework.TestCase;

/**
 * Section numbers are those of the note doc/literal.txt.
 */
public class ObjectLiteralTest extends TestCase {

    public ObjectLiteralTest(String name) {
        super(name);
    }

    private static Map read(String text) {
        return ObjectLiteral.read(text);
    }

    /** That reading fails, at that character and for that reason. */
    private void assertMistake(String complaint, String text) {
        try {
            read(text);
            fail("read without complaint: " + text);
        } catch (IllegalArgumentException e) {
            assertEquals(text, complaint, e.getMessage());
        }
    }

    // Reading

    /** 2.1, 2.2, 3.2 */
    public void testAnObjectIsReadAsAMapOfItsMembers() {
        Map read = read("{ work: \"PREFIX/0042\", revision: 3,"
                        + " urgent: true, held: false, note: null }");

        assertEquals(5, read.size());
        assertEquals("PREFIX/0042", read.get("work"));
        assertEquals(new Long(3), read.get("revision"));
        assertEquals(Boolean.TRUE, read.get("urgent"));
        assertEquals(Boolean.FALSE, read.get("held"));
        assert(read.containsKey("note"));
        assert(read.get("note") == null);
    }

    /** 2.2, 2.3, 3.2 */
    public void testObjectsAndArraysMayBeWithinOneAnother() {
        Map read = read("{author:{surname:\"O'Brien\",initials:[\"F\",\"X\"]},"
                        + "sizes:[[1,2],[]],empty:{}}");

        Map author = (Map) read.get("author");
        assertEquals("O'Brien", author.get("surname"));
        assertEquals(Arrays.asList(new String[] {"F", "X"}),
                     author.get("initials"));
        List sizes = (List) read.get("sizes");
        assertEquals(Arrays.asList(new Long[] {new Long(1), new Long(2)}),
                     sizes.get(0));
        assertEquals(new ArrayList(), sizes.get(1));
        assertEquals(new HashMap(), read.get("empty"));
    }

    /** 2.2 */
    public void testANameMayBeBareOrAString() {
        Map read = read("{ _a$1: 1, \"two words\": 2, 'x.y': 3 }");

        assertEquals(new Long(1), read.get("_a$1"));
        assertEquals(new Long(2), read.get("two words"));
        assertEquals(new Long(3), read.get("x.y"));
    }

    /** 2.4 */
    public void testAStringMayBeInEitherQuotesAndHaveEscapes() {
        Map read = read("{ a: 'say \"when\"', b: \"it's\","
                        + " c: \"\\\\ \\\" \\' \\n \\r \\t \\b \\f\","
                        + " d: '\\u00e9t\\u00E9', e: \"\" }");

        assertEquals("say \"when\"", read.get("a"));
        assertEquals("it's", read.get("b"));
        assertEquals("\\ \" ' \n \r \t \b \f", read.get("c"));
        assertEquals("\u00e9t\u00e9", read.get("d"));
        assertEquals("", read.get("e"));
    }

    /** 2.5, 3.2 */
    public void testNumbersAreReadExactly() {
        Map read = read("{ a: 0, b: -17, c: 12.50, d: -0.5,"
                        + " e: 123456789012345678901234567890 }");

        assertEquals(new Long(0), read.get("a"));
        assertEquals(new Long(-17), read.get("b"));
        assertEquals(new BigDecimal("12.50"), read.get("c"));
        assertEquals(new BigDecimal("-0.5"), read.get("d"));
        assertEquals(new BigDecimal("123456789012345678901234567890"),
                     read.get("e"));
    }

    /** 2.6 */
    public void testBlankSpaceMayStandBetweenTheParts() {
        Map read = read(" \t{\n  a :\r\n 1 ,\n  b : [ 1 , 2 ]\n}\n ");

        assertEquals(new Long(1), read.get("a"));
        assertEquals(2, ((List) read.get("b")).size());
        assertEquals(new HashMap(), read("{}"));
    }

    /** 2.7 */
    public void testCommentsMayStandWhereBlankSpaceMay() {
        Map read = read("// The mail worker.\n"
                        + "{ a: 1, // one\n"
                        + "  /* two,\n     on two lines */ b: /**/ 2,\n"
                        + "  c: \"// not a comment\", d: '/* nor this */'\n"
                        + "} // and after\n/* the end */");

        assertEquals(4, read.size());
        assertEquals(new Long(1), read.get("a"));
        assertEquals(new Long(2), read.get("b"));
        assertEquals("// not a comment", read.get("c"));
        assertEquals("/* nor this */", read.get("d"));
    }

    /** 2.7, 3.3 */
    public void testMistakesInComments() {
        assertMistake("character 9: the comment is not ended",
                      "{ a: 1, /* one\n b: 2 }");
        assertMistake("character 6: a value was expected", "{ a: / 2 }");
    }

    /** 3.1 */
    public void testTheTextMustBeOneObjectAndNothingMore() {
        assertMistake("character 1: an object was expected, beginning {",
                      "[1, 2]");
        assertMistake("character 1: an object was expected, beginning {",
                      "");
        assertMistake("character 3: an object was expected, beginning {",
                      "  \"a\"");
        assertMistake("character 10: nothing was expected after the object",
                      "{ a: 1 } x");
    }

    /** 3.3 */
    public void testWhatIsNotInTheNotationIsAMistakeWithItsPlace() {
        assertMistake("character 9: a name was expected", "{ a: 1, }");
        assertMistake("character 3: a name was expected", "{ 1: 2 }");
        assertMistake("character 5: a colon was expected after the name a",
                      "{ a 1 }");
        assertMistake("character 6: a value was expected", "{ a: }");
        assertMistake("character 6: a value was expected", "{ a: yes }");
        assertMistake("character 6: a value was expected", "{ a: .5 }");
        assertMistake("character 11: a comma or } was expected",
                      "{ a: true false }");
        assertMistake("character 7: a comma or } was expected", "{ a: 1");
        assertMistake("character 9: a comma or ] was expected",
                      "{ a: [1 2] }");
        assertMistake("character 9: a value was expected", "{ a: [1,] }");
        assertMistake("character 9: the name a is given twice",
                      "{ a: 1, a: 2 }");
    }

    /** 2.4, 3.3 */
    public void testMistakesInStrings() {
        assertMistake("character 6: the string is not ended",
                      "{ a: \"abc }");
        assertMistake("character 6: the string is not ended",
                      "{ a: \"abc\ndef\" }");
        assertMistake("character 8: \\q is not an escape",
                      "{ a: \"a\\q\" }");
        assertMistake("character 7: \\u wants four hexadecimal digits",
                      "{ a: \"\\u12g4\" }");
        assertMistake("character 7: \\u wants four hexadecimal digits",
                      "{ a: \"\\u12\" }");
    }

    /** 2.5, 3.3 */
    public void testMistakesInNumbers() {
        assertMistake("character 6: a number of several digits may not"
                      + " begin with 0", "{ a: 017 }");
        assertMistake("character 8: a digit was expected after the point",
                      "{ a: 5. }");
        assertMistake("character 7: a digit was expected after the minus",
                      "{ a: - 5 }");
        assertMistake("character 7: a comma or } was expected",
                      "{ a: 1e3 }");
    }

    // Writing

    private static Map example() {
        Map author = new TreeMap();
        author.put("surname", "O'Brien");
        author.put("initials", Arrays.asList(new String[] {"F", "X"}));
        Map object = new TreeMap();
        object.put("work", "PREFIX/0042");
        object.put("revision", new Integer(3));
        object.put("author", author);
        object.put("urgent", Boolean.TRUE);
        object.put("note", null);
        object.put("fee", new BigDecimal("12.50"));
        return object;
    }

    /** 4.1, 4.2, 4.3 */
    public void testAMapIsWrittenAsAnObjectOnOneLine() {
        assertEquals("{ author: { initials: [\"F\", \"X\"],"
                     + " surname: \"O'Brien\" }, fee: 12.50, note: null,"
                     + " revision: 3, urgent: true, work: \"PREFIX/0042\" }",
                     ObjectLiteral.write(example()));
    }

    /** 4.3 */
    public void testEmptyObjectsAndArraysAreWrittenShort() {
        Map object = new TreeMap();
        object.put("a", new HashMap());
        object.put("b", new ArrayList());

        assertEquals("{ a: {}, b: [] }", ObjectLiteral.write(object));
        assertEquals("{}", ObjectLiteral.write(new HashMap()));
    }

    /** 2.2, 4.3 */
    public void testANameThatCannotBeBareIsWrittenAsAString() {
        Map object = new TreeMap();
        object.put("two words", new Long(2));
        object.put("1st", new Long(1));
        object.put("", new Long(0));
        object.put("_ok$", new Long(3));

        assertEquals("{ \"\": 0, \"1st\": 1, _ok$: 3, \"two words\": 2 }",
                     ObjectLiteral.write(object));
    }

    /** 4.3 */
    public void testWhatIsNotPrintableAsciiIsWrittenAsAnEscape() {
        Map object = new TreeMap();
        object.put("a", "say \"when\"\\ \n\t\r\b\f");
        object.put("b", "\u00e9t\u00e9 \u2014 \u0001~");

        assertEquals("{ a: \"say \\\"when\\\"\\\\ \\n\\t\\r\\b\\f\","
                     + " b: \"\\u00e9t\\u00e9 \\u2014 \\u0001~\" }",
                     ObjectLiteral.write(object));
    }

    /** 4.4 */
    public void testWhatIsWrittenReadsBackEqual() {
        Map object = example();
        object.put("revision", new Long(3));
        object.put("b", "\u00e9t\u00e9 \u2014 \u0001~ \"'\\\n");
        object.put("big", new BigDecimal("123456789012345678901234567890"));

        assertEquals(object, read(ObjectLiteral.write(object)));
    }

    /** 4.1 */
    public void testOtherClassesAreNotWritten() {
        Map object = new TreeMap();
        object.put("a", new Double(1.5));
        try {
            ObjectLiteral.write(object);
            fail("a Double was written");
        } catch (IllegalArgumentException e) {
            assertEquals("a: a java.lang.Double cannot be written",
                         e.getMessage());
        }
        Map keyed = new HashMap();
        keyed.put(new Integer(1), "x");
        try {
            ObjectLiteral.write(keyed);
            fail("a name that is not a String was written");
        } catch (IllegalArgumentException expected) {
        }
    }

    /** 4.1 */
    public void testEveryWholeNumberClassIsWritten() {
        Map object = new TreeMap();
        object.put("a", new Short((short) -1));
        object.put("b", new Byte((byte) 2));
        object.put("c", new BigInteger("30000000000000000000"));

        assertEquals("{ a: -1, b: 2, c: 30000000000000000000 }",
                     ObjectLiteral.write(object));
    }

    // Names and texts

    /** 5.1, 5.2, 5.3 */
    public void testWhatWasReadCanBeHadAsNamesAndTexts() {
        Map texts = ObjectLiteral.texts(read(
                "{ work: \"PREFIX/0042\", revision: 3, fee: 12.50,"
                + " urgent: true, note: null,"
                + " author: { surname: \"O'Brien\", initials: [\"F\", \"X\"] },"
                + " editors: [ { surname: \"Hale\" }, { surname: \"Ito\" } ],"
                + " none: [], nothing: {} }"));

        Map expected = new HashMap();
        expected.put("work", "PREFIX/0042");
        expected.put("revision", "3");
        expected.put("fee", "12.50");
        expected.put("urgent", "true");
        expected.put("note", null);
        expected.put("author.surname", "O'Brien");
        expected.put("author.initials[0]", "F");
        expected.put("author.initials[1]", "X");
        expected.put("editors[0].surname", "Hale");
        expected.put("editors[1].surname", "Ito");
        assertEquals(expected, texts);
    }

    /** 5.3 */
    public void testANameThatCannotBeBareCannotBePartOfAPath() {
        try {
            ObjectLiteral.texts(read("{ a: { 'x.y': 1 } }"));
            fail("a path was made");
        } catch (IllegalArgumentException e) {
            assertEquals("a: the name \"x.y\" cannot be part of a path",
                         e.getMessage());
        }
    }
}
