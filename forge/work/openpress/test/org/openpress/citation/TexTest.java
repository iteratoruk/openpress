/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 The Open Press Project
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
package org.openpress.citation;

import junit.framework.TestCase;

/**
 * Plain text as TeX reads it (note doc/citation.txt, CITE-1, 4).
 */
public class TexTest extends TestCase {

    public TexTest(String name) {
        super(name);
    }

    public void testOrdinaryTextIsLeftAsItIs() {
        assertEquals("Who Bought Railway Shares in 1845? (A reply.)",
                     Tex.of("Who Bought Railway Shares in 1845? (A reply.)"));
    }

    /** 4.1 */
    public void testTheCharactersTexKeepsAreWrittenAsCommands() {
        assertEquals("Profit \\& Loss: 50\\% of \\$100, \\#3, a\\_b",
                     Tex.of("Profit & Loss: 50% of $100, #3, a_b"));
        assertEquals("a\\~{}b\\^{}c", Tex.of("a~b^c"));
        assertEquals("C:\\textbackslash{}TEMP, 1 \\textless{} 2"
                     + " \\textgreater{} 0, a\\textbar{}b",
                     Tex.of("C:\\TEMP, 1 < 2 > 0, a|b"));
    }

    /** 4.2 */
    public void testABraceIsNeverWrittenAsABrace() {
        assertEquals("the set \\textbraceleft{}1845\\textbraceright{} and"
                     + " \\textbraceright{}\\textbraceleft{}",
                     Tex.of("the set {1845} and }{"));
    }

    /** 4.3 */
    public void testAccentedLettersAreTexsAccents() {
        assertEquals("caf{\\'e} na{\\\"\\i}f, {\\`A} la Fran{\\c{c}}aise,"
                     + " Espa{\\~n}a, Gr{\\\"u}{\\ss}e, {\\^o}",
                     Tex.of("caf\u00e9 na\u00eff, \u00c0 la Fran\u00e7aise,"
                            + " Espa\u00f1a, Gr\u00fc\u00dfe, \u00f4"));
        assertEquals("{\\AA}ngstr{\\\"o}m, {\\AE}sop, {\\ae}, {\\O}rsted,"
                     + " S{\\o}ren, {\\aa}, {\\c{C}}, {\\'\\i}, {\\'Y},"
                     + " {\\\"y}",
                     Tex.of("\u00c5ngstr\u00f6m, \u00c6sop, \u00e6,"
                            + " \u00d8rsted,"
                            + " S\u00f8ren, \u00e5, \u00c7, \u00ed, \u00dd,"
                            + " \u00ff"));
    }

    /** 4.3 */
    public void testTheOtherSignsOfLatin1ThatTexHas() {
        assertEquals("\\pounds{}100, \\S{}3, \\P{}4, \\copyright{} 2000,"
                     + " 2 $\\times$ 3, 6 $\\div$ 2, !`Hola! ?`Qu{\\'e}?,"
                     + " p.~3",
                     Tex.of("\u00a3100, \u00a73, \u00b64, \u00a9 2000,"
                            + " 2 \u00d7 3, 6 \u00f7 2, \u00a1Hola!"
                            + " \u00bfQu\u00e9?, p.\u00a03"));
    }

    /** 4.4 */
    public void testDashesAndTurnedQuotationMarks() {
        assertEquals("1820--1845 --- a ``mania'', `so' called",
                     Tex.of("1820\u20131845 \u2014 a \u201cmania\u201d,"
                            + " \u2018so\u2019 called"));
    }

    /** 4.5 */
    public void testAnEndOfLineIsASpaceAndTheRestIsLeft() {
        assertEquals("one two three four", Tex.of("one\ttwo\nthree\rfour"));
        assertEquals("\u0141od\u017a", Tex.of("\u0141od\u017a"));
        assertEquals("\u00de\u00f0 \u00ab", Tex.of("\u00de\u00f0 \u00ab"));
    }

    /** CITE-2, 4.1 */
    public void testAnAccentAndItsLetterAreTheAccentedLetter() {
        assertEquals("caf\u00e9 \u00e9 \u00e9 na\u00efve \u00e0"
                     + " \u00c0 \u00f4 \u00f1 Fran\u00e7aise \u00e7a"
                     + " \u00c7",
                     Tex.plain("caf{\\'e} \\'e \\'{e} na{\\\"\\i}ve \\`a"
                               + " {\\`A}"
                               + " \\^o {\\~n} Fran\\c{c}aise \\c ca"
                               + " {\\c{C}}"));
        // No such letter: the letter without its accent.
        assertEquals("Dvoz, Zaz", Tex.plain("Dvo\\'z, \\\"Za\\^z"));
    }

    /** CITE-2, 4.2 */
    public void testLettersAndSignsThatAreCommands() {
        assertEquals("Gr\u00fc\u00dfe, \u00c6sop, \u00e6, \u0153uvre,"
                     + " \u00d8rsted, S\u00f8ren, \u00c5, \u00e5,"
                     + " \u0141\u00f3, \u0142",
                     Tex.plain("Gr{\\\"u}{\\ss}e, {\\AE}sop, \\ae, \\oe uvre,"
                               + " {\\O}rsted, S{\\o}ren, \\AA, {\\aa},"
                               + " {\\L}{\\'o}, \\l"));
        assertEquals("\u00a3100, \u00a73, \u00b64, \u00a9 2000,"
                     + " 2 \u00d7 3, 6 \u00f7 2, $5 & 50% of #3, a_b, {x}",
                     Tex.plain("\\pounds{}100, \\S{}3, \\P{}4,"
                               + " \\copyright{} 2000,"
                               + " 2 $\\times$ 3, 6 $\\div$ 2, \\$5 \\&"
                               + " 50\\% of \\#3, a\\_b, \\{x\\}"));
        assertEquals("C:\\TEMP, 1 < 2 > 0, a|b, {1845}, a~b^c",
                     Tex.plain("C:\\textbackslash{}TEMP, 1 \\textless{} 2"
                               + " \\textgreater{} 0, a\\textbar{}b,"
                               + " \\textbraceleft{}1845\\textbraceright{},"
                               + " a\\~{}b\\^{}c"));
    }

    /** CITE-2, 4.3 */
    public void testTiesDashesAndQuotationMarks() {
        assertEquals("M. C. Reed, 1820\u20131845 \u2014 a \u201cmania\u201d,"
                     + " it's `so', \u00a1Hola! \u00bfQu\u00e9?",
                     Tex.plain("M.~C.~Reed, 1820--1845 --- a ``mania'',"
                               + " it's `so', !`Hola! ?`Qu{\\'e}?"));
        assertEquals("a b c d ef gh",
                     Tex.plain("a\\ b\\,c\\\\d e\\-f g\\/h"));
    }

    /** CITE-2, 4.4 */
    public void testBracesAndTheNamesOfOtherCommandsAreDropped() {
        assertEquals("De Jure and De Jure and De Jure, BBC History",
                     Tex.plain("\\emph{De Jure} and {\\em De Jure} and"
                               + " \\textit{De Jure}, {BBC} {H}istory"));
        assertEquals("x^2 + y_1", Tex.plain("$x^2 + y_1$"));
        assertEquals("", Tex.plain(""));
        // Whatever it is given, it does not fail.
        assertEquals("a", Tex.plain("a\\"));
        assertEquals("a", Tex.plain("a\\'"));
        assertEquals("ab", Tex.plain("a{b"));
        assertEquals("a", Tex.plain("a\\c"));
    }

    /** CITE-2, 4: what CITE-1 wrote comes back as it was typed. */
    public void testWhatWasWrittenAsTexComesBackAsTyped() {
        String typed = "Profit & Loss {1845}: 50% of \u00a3100 ~ caf\u00e9,"
            + " C:\\TEMP, 1 < 2 > 0, a|b, x^y, #3, a_b, $5, \u00a73, \u00b6,"
            + " \u00a9, 2 \u00d7 3, 6 \u00f7 2, \u00a1Hola! \u00bfQu\u00e9?,"
            + " Gr\u00fc\u00dfe na\u00eff \u00c5 \u00e7 \u00dd \u00ff \u00c6"
            + " \u00f8, 1820\u20131845 \u2014 \u201cmania\u201d, it's";
        assertEquals(typed, Tex.plain(Tex.of(typed)));
        StringBuffer letters = new StringBuffer();
        for (char c = 192; c <= 255; c++) {
            letters.append(c).append(' ');
        }
        assertEquals(letters.toString(),
                     Tex.plain(Tex.of(letters.toString())));
        assertEquals("p. 3 `so'",
                     Tex.plain(Tex.of("p.\u00a03 \u2018so\u2019")));
    }
}
