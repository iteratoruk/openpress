/*
 * iterator-text: editorial text, typed plainly, made into HTML.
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
package com.iterator.text;

import junit.framework.TestCase;

/**
 * Section numbers are those of the note doc/text.txt.
 */
public class MarkupTest extends TestCase {

    private Markup markup = new Markup();

    public MarkupTest(String name) {
        super(name);
    }

    private String html(String text) {
        return markup.toHtml(text);
    }

    /** What a text of one paragraph renders as, without the P. */
    private String inline(String text) {
        String html = html(text);
        assert(html, html.startsWith("<p>") && html.endsWith("</p>\n"));
        return html.substring(3, html.length() - 5);
    }

    // Blocks and paragraphs

    /** 3.1, 4.1 */
    public void testBlankLinesSeparateParagraphs() {
        assertEquals("<p>First line\nsecond line.</p>\n<p>Another.</p>\n",
                html("First line\nsecond line.\n\n\n  \nAnother.\n"));
    }

    /** 3.1 */
    public void testLinesMayEndInAnyOfThreeWays() {
        assertEquals("<p>a\nb</p>\n<p>c\nd</p>\n",
                     html("a  \r\nb\r\n\r\nc\rd"));
    }

    /** 3.3 */
    public void testNoTextRendersToNothing() {
        assertEquals("", html(null));
        assertEquals("", html(""));
        assertEquals("", html("\n\n   \n\t\n"));
    }

    // Headings

    /** 5.1, 5.2 */
    public void testAnUnderlinedLineIsAHeading() {
        assertEquals("<h2>The Journal</h2>\n<h3>Aims</h3>\n"
                + "<p>We publish.</p>\n<h3>Scope &amp; <em>Limits</em></h3>\n",
                html("The Journal\n===========\n\nAims\n---\nWe publish.\n\n"
                + "Scope & _Limits_\n--------------------\n"));
    }

    /** 5.1 */
    public void testTwoMarksDoNotUnderline() {
        assertEquals("<p>Title\n==</p>\n", html("Title\n=="));
        assertEquals("<p>===</p>\n", html("==="));
        assertEquals("<p>one\ntwo\n---</p>\n", html("one\ntwo\n---"));
    }

    /** 5.3 */
    public void testTheProgramSaysWhereHeadingsBegin() {
        assertEquals("<h4>Aims</h4>\n<h5>Detail</h5>\n",
                new Markup(4).toHtml("Aims\n====\n\nDetail\n------\n"));
        int[] refused = {0, 6};
        for (int i = 0; i < refused.length; i++) {
            try {
                new Markup(refused[i]);
                fail("made with " + refused[i]);
            } catch (IllegalArgumentException e) {
                assertEquals("headings begin at a level from 1 to 5, not "
                             + refused[i], e.getMessage());
            }
        }
    }

    // Lists

    /** 6.1 */
    public void testLinesBeginningWithAStarOrDashArePoints() {
        assertEquals("<ul>\n<li>one</li>\n<li>two\ngoes on\nand on</li>\n"
                + "<li>three <strong>now</strong></li>\n</ul>\n",
                html("* one\n* two\n  goes on\nand on\n- three *now*\n"));
    }

    /** 6.2 */
    public void testLinesBeginningWithANumberAreNumberedPoints() {
        assertEquals("<ol>\n<li>first</li>\n<li>second\n* not a point"
                + "</li>\n<li>tenth</li>\n</ol>\n",
                html("1. first\n2. second\n* not a point\n10. tenth\n"));
        assertEquals("<p>1999. It was a good year.</p>\n",
                     html("1999. It was a good year."));
    }

    /** 6.1, 6.2 */
    public void testWhatOnlyLooksLikeAPointIsAParagraph() {
        assertEquals("<p><strong>not a point</strong></p>\n",
                     html("*not a point*"));
        assertEquals("<p>-5 degrees</p>\n", html("-5 degrees"));
        assertEquals("<p>3.14 is near</p>\n", html("3.14 is near"));
        assertEquals("<p>*</p>\n", html("* "));
        assertEquals("<p>1.</p>\n", html("1. "));
    }

    /** 6.3 */
    public void testAListNeedsABlankLineBeforeIt() {
        assertEquals("<p>The authors:\n* Fenwick\n* O&#39;Brien</p>\n",
                     html("The authors:\n* Fenwick\n* O'Brien\n"));
        assertEquals("<p>The authors:</p>\n<ul>\n<li>Fenwick</li>\n</ul>\n",
                     html("The authors:\n\n* Fenwick\n"));
    }

    // Quotations

    /** 7.1 */
    public void testLinesBeginningWithAnAngleAreAQuotation() {
        assertEquals("<blockquote>\n<p>You said\nthis.</p>\n"
                + "<p>And that.</p>\n</blockquote>\n<p>Reply.</p>\n",
                html("> You said\n>this.\n>\n> And that.\n\nReply.\n"));
    }

    /** 7.1 */
    public void testAQuotationIsATextInItsOwnRight() {
        assertEquals("<blockquote>\n<ul>\n<li>a</li>\n<li>b</li>\n</ul>\n"
                + "<blockquote>\n<p>deeper</p>\n</blockquote>\n"
                + "</blockquote>\n",
                html("> * a\n> * b\n>\n> > deeper\n"));
    }

    // Text set as typed

    /** 8.1, 8.2 */
    public void testAnIndentedBlockIsSetAsTyped() {
        assertEquals("<p>Type:</p>\n<pre>cvs checkout x\n\n\n"
                + "  cd x &amp;&amp; make &lt;now&gt;</pre>\n<p>Done.</p>\n",
                html("Type:\n\n    cvs checkout x\n\n\n"
                + "      cd x && make <now>\n\nDone.\n"));
    }

    /** 8.1 */
    public void testThereAreNoMarksInTextSetAsTyped() {
        assertEquals("<pre>*x* _y_ http://a.org/ [http://a.org/ b]\n"
                + "* z</pre>\n",
                html("  *x* _y_ http://a.org/ [http://a.org/ b]\n  * z\n"));
    }

    // Rules

    /** 9.1 */
    public void testALineOfDashesIsARule() {
        assertEquals("<p>Above</p>\n<hr>\n<p>Below</p>\n",
                     html("Above\n\n---\n\nBelow\n"));
        assertEquals("<hr>\n<p>Below</p>\n", html("----------\nBelow\n"));
        assertEquals("<p>--</p>\n", html("--"));
    }

    // Emphasis

    /** 10.1 */
    public void testStarsAndUnderlinesEmphasise() {
        assertEquals("This is <strong>important</strong> and <em>Nature</em>"
                + " said so.",
                inline("This is *important* and _Nature_ said so."));
        assertEquals("<strong>very\nimportant</strong> <em>The Lancet</em>",
                     inline("*very\nimportant* _The Lancet_"));
        assertEquals("<strong><em>both</em></strong> and <em>a"
                     + " <strong>b</strong> c</em>",
                     inline("*_both_* and _a *b* c_"));
        assertEquals("(<em>Nature</em>, 1999) &quot;<strong>now</strong>"
                     + "&quot; <strong>no</strong>!",
                     inline("(_Nature_, 1999) \"*now*\" *no*!"));
    }

    /** 10.2, 10.3 */
    public void testMarksInsideWordsAndAloneAreOrdinary() {
        String[] plain = {
            "snake_case_names and file_name",
            "2*3*4",
            "a * b * c",
            "*unclosed and _unclosed",
            "_a_b",
            "a*b* c",
            "* *",
            "** and __ and ***",
            "*a *",
        };
        for (int i = 0; i < plain.length; i++) {
            assertEquals(plain[i], inline("x " + plain[i]).substring(2));
        }
    }

    // Links

    /** 11.1 */
    public void testAnAddressIsMadeALink() {
        assertEquals("See <a href=\"http://www.openpress.org/about.html\">"
                + "http://www.openpress.org/about.html</a>, or <a"
                + " href=\"ftp://ftp.openpress.org/pub/\">"
                + "ftp://ftp.openpress.org/pub/</a> (and <a"
                + " href=\"mailto:editor@openpress.org\">"
                + "mailto:editor@openpress.org</a>).",
                inline("See http://www.openpress.org/about.html, or"
                + " ftp://ftp.openpress.org/pub/ (and"
                + " mailto:editor@openpress.org)."));
        assertEquals("<a href=\"https://x.org/a_b_c?p=1&amp;q=2\">"
                     + "https://x.org/a_b_c?p=1&amp;q=2</a>",
                     inline("https://x.org/a_b_c?p=1&q=2"));
        assertEquals("&lt;<a href=\"http://x.org/\">http://x.org/</a>&gt;",
                     inline("<http://x.org/>"));
    }

    /** 11.2 */
    public void testALinkMayReadAsWords() {
        assertEquals("See <a href=\"http://www.openpress.org/\">the"
                + " <em>Open Press</em> site</a> today.",
                inline("See [http://www.openpress.org/ the _Open Press_"
                + " site] today."));
        assertEquals("<a href=\"http://www.openpress.org/\">"
                     + "http://www.openpress.org/</a>",
                     inline("[http://www.openpress.org/]"));
        assertEquals("<a href=\"http://a.org/\">see http://b.org/</a>",
                     inline("[http://a.org/ see http://b.org/]"));
        assertEquals("<a href=\"mailto:ed@openpress.org\">the\neditor</a>",
                     inline("[mailto:ed@openpress.org the\neditor]"));
    }

    /** 11.3 */
    public void testOtherBracketsAndAddressesAreOrdinary() {
        String[] plain = {
            "[1] and [sic]",
            "[javascript:alert(1) press here]",
            "javascript:alert(1) and file:///etc/passwd",
            "[never closed",
            "http:// and [http:// nothing] and mailto:",
            "xhttp://a.org/",
            "[]",
        };
        for (int i = 0; i < plain.length; i++) {
            assertEquals(plain[i], inline(plain[i]));
        }
    }

    // What is made

    /** 12.2 */
    public void testEveryMarkOfHtmlIsEscaped() {
        assertEquals("AT&amp;T &lt;script&gt;alert(&quot;x&quot;)"
                     + "&lt;/script&gt; it&#39;s &#233;t&#233; &#8212; &amp;amp;",
                     inline("AT&T <script>alert(\"x\")</script> it's"
                     + " \u00e9t\u00e9 \u2014 &amp;"));
        assertEquals("<a href=\"http://a.org/&#39;x&#39;&#233;\">w</a>",
                     inline("[http://a.org/'x'\u00e9 w]"));
    }

    /** 12.4 */
    public void testControlCharactersAreLeftOut() {
        assertEquals("ab c\td",
                     inline("a\u0000b\u0001 \u001bc\td\u007f\u0085"));
        assertEquals("<pre>a\tb</pre>\n", html(" a\u0008\tb"));
        assertEquals("<a href=\"http://a.org/x\">http://a.org/x</a>",
                     inline("http://a.org/\u0007x"));
    }

    /** 12.3 */
    public void testNoTextIsAMistake() {
        String[] odd = {"*", "_", "[", "]", ">", "> ", "=", "-", "1.", " ",
                        "\t*", "*_", "[http://", ">>>", "* *\n* _", "\r"};
        for (int i = 0; i < odd.length; i++) {
            assert(html(odd[i]) != null);
        }
        assertEquals("<blockquote>\n</blockquote>\n", html(">"));
    }
}
