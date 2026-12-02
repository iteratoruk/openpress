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
package com.iterator.commons.html;

import junit.framework.TestCase;

/**
 * Section numbers are those of the note doc/html.txt.
 */
public class HtmlTest extends TestCase {

    public HtmlTest(String name) {
        super(name);
    }

    private static String escaped(String text) {
        StringBuffer out = new StringBuffer();
        Html.escape(text, out);
        return out.toString();
    }

    /** 2.1 */
    public void testTheMarksOfHtmlAreWrittenAsReferences() {
        assertEquals("p &lt; 0.05 &amp; q &gt; 1 at &quot;AT&amp;T&quot;",
                     escaped("p < 0.05 & q > 1 at \"AT&T\""));
        assertEquals("&amp;amp; &lt;script&gt;",
                     escaped("&amp; <script>"));
    }

    /** 2.2 */
    public void testTheApostropheIsWrittenAsItsNumber() {
        assertEquals("isn&#39;t", escaped("isn't"));
    }

    /** 2.3 */
    public void testCharactersOutsideAsciiAreWrittenAsNumbers() {
        assertEquals("&#201;t&#233; &#8212; fin&#160;&#65535;",
                     escaped("\u00c9t\u00e9 \u2014 fin\u00a0\uffff"));
    }

    /** 2.4 */
    public void testControlCharactersAreLeftOut() {
        assertEquals("abcd", escaped("a\u0000b\u0008c\u001b\u007f\u0080"
                                     + "\u009fd"));
        assertEquals("a\tb\nc\r\nd", escaped("a\tb\nc\r\nd"));
    }

    /** 2.5 */
    public void testEveryOtherCharacterIsKept() {
        StringBuffer plain = new StringBuffer();
        for (char c = ' '; c <= '~'; c++) {
            if ("&<>\"'".indexOf(c) < 0) {
                plain.append(c);
            }
        }
        assertEquals(90, plain.length());
        assertEquals(plain.toString(), escaped(plain.toString()));
        assertEquals("", escaped(""));
    }

    /** 2.6 */
    public void testTheEscapedTextIsAddedToTheEnd() {
        StringBuffer out = new StringBuffer("<b>");
        Html.escape("a<b", out);
        Html.escape("&", out);
        assertEquals("<b>a&lt;b&amp;", out.toString());
    }
}
