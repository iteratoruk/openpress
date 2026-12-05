/*
 * iterator-template: pages and letters from templates.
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
package com.iterator.template;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.bind.Binder;
import com.iterator.commons.convert.ConverterRegistry;

/**
 * Section numbers are those of the note doc/template.txt.
 */
public class TemplatesTest extends TestCase {

    private File directory;
    private Templates templates;
    private Paper paper;
    private Map values;

    public TemplatesTest(String name) {
        super(name);
    }

    protected void setUp() {
        directory = new File("/tmp/templates-test-"
                             + System.currentTimeMillis());
        directory.mkdir();
        new File(directory, "mail").mkdir();
        templates = new Templates(directory,
                                  new Binder(new ConverterRegistry()));
        paper = new Paper();
        paper.setTitle("On Small Particles");
        paper.setPages(12);
        paper.setReceived(new Date(949276800000L));
        paper.getAuthors().add(new Author("Fenwick"));
        paper.getAuthors().add(new Author("O'Brien"));
        values = new HashMap();
        values.put("paper", paper);
        values.put("greeting", "Dear");
        values.put("nothing", null);
    }

    protected void tearDown() {
        remove(directory);
    }

    private static void remove(File file) {
        String[] within = file.list();
        for (int i = 0; within != null && i < within.length; i++) {
            remove(new File(file, within[i]));
        }
        file.delete();
    }

    private void write(String name, String text) {
        try {
            FileWriter writer = new FileWriter(new File(directory, name));
            writer.write(text);
            writer.close();
        } catch (IOException e) {
            throw new RuntimeException(e.toString());
        }
    }

    /**
     * The name of the template text() or html() made last.  Each has
     * a file of its own: one written twice within a second would not
     * be seen to have changed (9.2).
     */
    private String last;
    private int made = 0;

    /** What a plain text template of that text renders as. */
    private String text(String template) {
        last = "t" + ++made + ".txt";
        write(last, template);
        return templates.render(last, values);
    }

    /** What an HTML template of that text renders as. */
    private String html(String template) {
        last = "t" + ++made + ".html";
        write(last, template);
        return templates.render(last, values);
    }

    private void assertMistake(String complaint, String template) {
        try {
            String rendered = text(template);
            fail("rendered: " + rendered);
        } catch (TemplateException e) {
            assertEquals("template " + last + ", " + complaint,
                         e.getMessage());
        }
    }

    // Values

    /** 3.1, 3.2 */
    public void testTextIsCopiedAndValuesPutIn() {
        assertEquals("Dear Dr Fenwick,\n\n"
                + "Your paper \"On Small Particles\" (12 pages) was received"
                + " on 2000-01-31.\n",
                text("${greeting} Dr ${paper.authors[0].surname},\n\n"
                + "Your paper \"${paper.title}\" (${paper.pages} pages) was"
                + " received on ${paper.received}.\n"));
    }

    /** 3.2 */
    public void testAnAbsentValuePutsInNothing() {
        paper.setTitle(null);

        assertEquals("[][][]",
                text("[${paper.title}][${nothing}][${paper.editor.surname}]"));
    }

    /** 3.3 */
    public void testANameUnderWhichNothingWasGivenIsAMistake() {
        assertMistake("line 2: there is no value named papr",
                      "Dear author,\nYour paper ${papr.title}\n");
    }

    /** 3.3 */
    public void testAPathThatCannotBeFollowedIsAMistake() {
        try {
            text("${paper.tittle}");
            fail("rendered");
        } catch (TemplateException e) {
            assert(e.getMessage(), e.getMessage().startsWith(
                    "template " + last + ", line 1: paper.tittle: "));
        }
    }

    /** 3.4 */
    public void testADollarIsOrdinaryExceptBeforeABrace() {
        assertEquals("costs $20, $$ and ${x} and a$",
                     text("costs $20, $$ and $${x} and a$"));
    }

    /** 3.1, 10.1 */
    public void testAPlaceThatIsNotClosedIsAMistake() {
        assertMistake("line 2: ${ is not closed",
                      "Dear author,\nYour paper ${paper.title\nis here.\n");
        assertMistake("line 1: ${} names nothing", "a ${ } b");
    }

    // Escaping

    /** 4.1, 4.2 */
    public void testInHtmlAValueHasItsMarksEscaped() {
        paper.setTitle("Growth when p < 0.05 & q > 1 at \"AT&T\", isn't it");

        assertEquals("<h1>Growth when p &lt; 0.05 &amp; q &gt; 1 at"
                     + " &quot;AT&amp;T&quot;, isn&#39;t it</h1>\n",
                     html("<h1>${paper.title}</h1>\n"));
    }

    /** 4.2 */
    public void testInHtmlCharactersOutsideAsciiBecomeReferences() {
        paper.setTitle("\u00c9t\u00e9 \u2014 fin");

        assertEquals("<h1>&#201;t&#233; &#8212; fin</h1>",
                     html("<h1>${paper.title}</h1>"));
    }

    /** 4.2 */
    public void testInHtmlControlCharactersAreLeftOut() {
        paper.setTitle("On\u0000 Small\u001b Particles\u0085");

        assertEquals("<h1>On Small Particles</h1>",
                     html("<h1>${paper.title}</h1>"));
    }

    /** 4.3 */
    public void testAValueMayBePutIntoHtmlAsItIs() {
        paper.setSummary("<p>We find <em>x</em> &amp; y.</p>");

        assertEquals("<div><p>We find <em>x</em> &amp; y.</p></div>",
                     html("<div>$!{paper.summary}</div>"));
    }

    /** 4.4 */
    public void testInPlainTextNothingIsEscaped() {
        paper.setTitle("p < 0.05 & \"AT&T\" \u00e9");

        assertEquals("p < 0.05 & \"AT&T\" \u00e9 / p < 0.05 & \"AT&T\" \u00e9",
                     text("${paper.title} / $!{paper.title}"));
    }

    // Conditions

    /** 5.1, 8.1 */
    public void testLinesAreRenderedOnlyIfTheConditionHolds() {
        String template = "Dear author,\n"
                + "#if paper.accepted\n"
                + "We are glad.\n"
                + "#else\n"
                + "We are sorry.\n"
                + "#end\n"
                + "Yours,\n";

        assertEquals("Dear author,\nWe are sorry.\nYours,\n", text(template));
        paper.setAccepted(true);
        assertEquals("Dear author,\nWe are glad.\nYours,\n", text(template));
    }

    /** 5.1 */
    public void testTheFirstConditionThatHoldsIsTheOneTaken() {
        String template = "#if paper.pages > 20\n"
                + "long\n"
                + "#elseif paper.pages > 10\n"
                + "middling\n"
                + "#elseif paper.pages > 5\n"
                + "short\n"
                + "#else\n"
                + "a note\n"
                + "#end\n";

        assertEquals("middling\n", text(template));
        paper.setPages(3);
        assertEquals("a note\n", text(template));
        paper.setPages(30);
        assertEquals("long\n", text(template));
    }

    /** One line of yes or no for a condition. */
    private boolean holds(String condition) {
        String rendered = text("#if " + condition + "\nyes\n#else\nno\n#end\n");
        assert(rendered, "yes\n".equals(rendered) || "no\n".equals(rendered));
        return "yes\n".equals(rendered);
    }

    /** 5.3 */
    public void testWhatAValueAloneComesTo() {
        paper.setKeywords(new String[0]);
        values.put("zero", new Integer(0));
        values.put("blank", "");

        assert(holds("paper.title"));
        assert(holds("paper.pages"));
        assert(holds("paper.authors"));
        assert(holds("paper"));
        assert(holds("true"));
        assert(!holds("paper.accepted"));
        assert(!holds("nothing"));
        assert(!holds("paper.editor.surname"));
        assert(!holds("zero"));
        assert(!holds("blank"));
        assert(!holds("paper.keywords"));
        assert(!holds("false"));
        assert(!holds("null"));
    }

    /** 5.2, 5.4 */
    public void testValuesAreComparedForEquality() {
        assert(holds("paper.pages == 12"));
        assert(holds("paper.pages == 12.0"));
        assert(holds("paper.pages == \"12\""));
        assert(holds("paper.pages != 13"));
        assert(holds("paper.title == 'On Small Particles'"));
        assert(holds("paper.title != \"on small particles\""));
        assert(holds("paper.accepted == false"));
        assert(holds("paper.received == \"2000-01-31\""));
        assert(holds("nothing == null"));
        assert(holds("nothing == paper.editor.surname"));
        assert(holds("paper.title != null"));
        assert(!holds("paper.title == nothing"));
        assert(!holds("paper.pages != 12"));
    }

    /** 5.2, 5.5 */
    public void testValuesOfAKindArePutInOrder() {
        assert(holds("paper.pages > 10"));
        assert(holds("paper.pages >= 12"));
        assert(holds("paper.pages <= 12"));
        assert(holds("paper.pages < 12.5"));
        assert(!holds("paper.pages < 12"));
        assert(!holds("paper.pages > 12"));
        assert(holds("-1 < 0"));
        assert(holds("paper.title < \"Zebra\""));
        assert(holds("paper.title >= \"On\""));
        assert(holds("paper.received <= paper.received"));
        assert(!holds("nothing < 3"));
        assert(!holds("nothing >= 3"));
    }

    /** 5.5 */
    public void testValuesOfUnlikeKindsCannotBePutInOrder() {
        assertMistake("line 1: \"On Small Particles\" and 3 cannot be put"
                      + " in order",
                      "#if paper.title < 3\nyes\n#end\n");
    }

    /** 5.2 */
    public void testConditionsAreJoinedAndGrouped() {
        assert(holds("paper.pages > 10 and paper.title"));
        assert(!holds("paper.pages > 10 and paper.accepted"));
        assert(holds("paper.accepted or paper.pages > 10"));
        assert(holds("not paper.accepted"));
        assert(!holds("not paper.accepted and paper.accepted"));
        assert(holds("not (paper.accepted and paper.accepted)"));
        // "and" before "or".
        assert(holds("true or false and false"));
        assert(!holds("(true or false) and false"));
        assert(holds("not paper.accepted and not nothing or false"));
    }

    /** 5.2, 10.1 */
    public void testAConditionThatCannotBeUnderstoodIsAMistake() {
        assertMistake("line 1: #if wants a condition", "#if\nyes\n#end\n");
        assertMistake("line 1: \"paper.pages >\": a value was expected"
                      + " at the end", "#if paper.pages >\nyes\n#end\n");
        assertMistake("line 1: \"(paper.pages\": a ) was expected at the"
                      + " end", "#if (paper.pages\nyes\n#end\n");
        assertMistake("line 1: \"paper.pages 12\": 12 was not expected",
                      "#if paper.pages 12\nyes\n#end\n");
        assertMistake("line 1: \"paper.title == 'On\": the string is not"
                      + " ended", "#if paper.title == 'On\nyes\n#end\n");
        assertMistake("line 1: \"paper.pages = 12\": = was not expected",
                      "#if paper.pages = 12\nyes\n#end\n");
    }

    // Repetition

    /** 6.1 */
    public void testLinesAreRepeatedForEachMember() {
        paper.setKeywords(new String[] {"dust", "motion"});

        assertEquals("Authors:\n"
                + "  Fenwick (On Small Particles)\n"
                + "  O'Brien (On Small Particles)\n"
                + "Keywords:\n"
                + "  dust\n"
                + "  motion\n",
                text("Authors:\n"
                + "#each author in paper.authors\n"
                + "  ${author.surname} (${paper.title})\n"
                + "#end\n"
                + "Keywords:\n"
                + "  #each word in paper.keywords\n"
                + "  ${word}\n"
                + "  #end\n"));
    }

    /** 6.1, 8.3 */
    public void testDirectivesNest() {
        assertEquals("Fenwick first\nO'Brien\n",
                text("#each author in paper.authors\n"
                + "#if author.surname == \"Fenwick\"\n"
                + "${author.surname} first\n"
                + "#else\n"
                + "${author.surname}\n"
                + "#end\n"
                + "#end\n"));
    }

    /** 6.2 */
    public void testAnAbsentListIsAnEmptyOne() {
        assertEquals("Keywords:\nEnd\n",
                text("Keywords:\n#each word in paper.keywords\n${word}\n"
                + "#end\nEnd\n"));
    }

    /** 6.2, 10.1 */
    public void testWhatIsNotAListCannotBeRepeatedOver() {
        assertMistake("line 1: paper.title is not a list or an array",
                      "#each letter in paper.title\n${letter}\n#end\n");
        assertMistake("line 1: #each is written \"#each NAME in PATH\"",
                      "#each paper.authors\nx\n#end\n");
    }

    // Inclusion

    /** 7.1 */
    public void testATemplateIsIncludedInPlaceWithTheSameValues() {
        write("mail/signature.txt", "--\nThe Editors, re ${paper.title}\n");

        assertEquals("Dear author,\n--\nThe Editors, re On Small Particles\n"
                + "PS\n",
                text("Dear author,\n#include mail/signature.txt\nPS\n"));
    }

    /** 7.1, 4.1 */
    public void testAnIncludedTemplateIsOfItsOwnKind() {
        paper.setTitle("p < q");
        write("title.html", "<b>${paper.title}</b>");
        write("title.txt", "${paper.title}");

        assertEquals("p < q \n<b>p &lt; q</b>",
                text("${paper.title} \n#include title.html\n"));
        assertEquals("<i>p &lt; q</i>\np < q",
                html("<i>${paper.title}</i>\n#include title.txt\n"));
    }

    /** 7.2 */
    public void testATemplateThatIncludesItselfIsAMistake() {
        write("a.txt", "a\n#include b.txt\n");
        write("b.txt", "b\n#include a.txt\n");
        try {
            templates.render("a.txt", values);
            fail("rendered");
        } catch (TemplateException e) {
            assertEquals("template b.txt, line 2: a.txt includes itself, by"
                         + " way of b.txt", e.getMessage());
        }
    }

    /** 7.1, 10.1 */
    public void testATemplateIncludedMustBeThere() {
        assertMistake("line 2: there is no template absent.txt",
                      "x\n#include absent.txt\n");
    }

    // Lines

    /** 8.1, 8.2 */
    public void testOnlyAKnownWordAfterTheHashMakesADirective() {
        assertEquals("#ffffff\n#top { color: #000000 }\n# a comment\n"
                + "#iffy\n#if x\n##\n  #end of text\nit is #if not at the"
                + " start\n",
                text("#ffffff\n#top { color: #000000 }\n# a comment\n"
                + "#iffy\n##if x\n###\n  ##end of text\nit is #if not at"
                + " the start\n"));
    }

    /** 8.1 */
    public void testADirectiveMayBeIndentedAndItsLineIsLeftOut() {
        assertEquals("<ul>\n    <li>Fenwick</li>\n    <li>O&#39;Brien</li>\n"
                + "</ul>\n",
                html("<ul>\n"
                + "  #each author in paper.authors  \n"
                + "    <li>${author.surname}</li>\n"
                + "  #end\n"
                + "</ul>\n"));
    }

    /** 8.4 */
    public void testAChoiceInsideATagIsMadeByBreakingTheLine() {
        paper.setAccepted(true);

        assertEquals("<input type=\"checkbox\" name=\"accepted\"\n"
                + "  checked\n>\n",
                html("<input type=\"checkbox\" name=\"accepted\"\n"
                + "#if paper.accepted\n"
                + "  checked\n"
                + "#end\n"
                + ">\n"));
    }

    /** 8.3, 10.1 */
    public void testDirectivesMustBelongTogether() {
        assertMistake("line 3: #end has nothing to end", "a\nb\n#end\n");
        assertMistake("line 2: #if is not ended",
                      "a\n#if paper.accepted\nb\n");
        assertMistake("line 1: #each is not ended",
                      "#each a in paper.authors\n#if a\nx\n#end\n");
        assertMistake("line 2: #else belongs to no #if",
                      "#each a in paper.authors\n#else\n#end\n");
        assertMistake("line 4: #elseif after #else",
                      "#if paper.accepted\na\n#else\n#elseif paper.pages\n"
                      + "#end\n");
        assertMistake("line 3: a second #else",
                      "#if paper.accepted\n#else\n#else\n#end\n");
        assertMistake("line 1: #include wants the name of a template",
                      "#include\n");
    }

    // Templates on disk

    /** 9.1 */
    public void testATemplateMustBeThereAndUnderTheDirectory() {
        try {
            templates.render("absent.html", values);
            fail("rendered");
        } catch (TemplateException e) {
            assertEquals("there is no template absent.html", e.getMessage());
        }
        write("t.txt", "x");
        assertEquals("x", templates.render("t.txt", values));
        String[] outside = {"../t.txt", "mail/../../t.txt", "/etc/passwd",
                            "mail/..", ""};
        for (int i = 0; i < outside.length; i++) {
            try {
                templates.render(outside[i], values);
                fail("rendered " + outside[i]);
            } catch (TemplateException e) {
                assertEquals("\"" + outside[i] + "\" is not the name of a"
                             + " template", e.getMessage());
            }
        }
    }

    /** 9.2 */
    public void testATemplateIsReadAgainWhenItsFileHasChanged() {
        assertEquals("first", text("first"));
        File file = new File(directory, last);
        long then = file.lastModified();

        // The same length, a later time.
        write(last, "later");
        file.setLastModified(then + 5000);
        assertEquals("later", templates.render(last, values));

        // The same time, another length.
        write(last, "second ${paper.pages}");
        file.setLastModified(then + 5000);
        assertEquals("second 12", templates.render(last, values));
    }

    /** 10.2, 3.2 */
    public void testATemplateWithNoLastLineEndIsRenderedWithoutOne() {
        assertEquals("a\nb", text("a\nb"));
        assertEquals("", text(""));
        assertEquals("a\r\nb\r\n", text("a\r\n#if paper.pages\r\nb\r\n#end\r\n"));
    }
}
