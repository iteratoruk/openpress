/*
 * iterator-container: makes the parts of a program and joins them up.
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
package com.iterator.container;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

import com.iterator.commons.literal.ObjectLiteral;

/**
 * Section numbers are those of the note doc/container.txt.
 */
public class ContainerTest extends TestCase {

    private static final String PACKAGE = "com.iterator.container.";

    public ContainerTest(String name) {
        super(name);
    }

    /** A container for a wiring in which classes are written short. */
    private static Container container(String wiring) {
        StringBuffer full = new StringBuffer();
        int from = 0;
        for (int at = wiring.indexOf("class: \""); at >= 0;
                at = wiring.indexOf("class: \"", from)) {
            full.append(wiring.substring(from, at + 8));
            if (Character.isUpperCase(wiring.charAt(at + 8))) {
                full.append(PACKAGE);
            }
            from = at + 8;
        }
        full.append(wiring.substring(from));
        return new Container(ObjectLiteral.read(full.toString()));
    }

    private static final String JOURNAL =
            " journal: { class: \"java.util.ArrayList\" },";

    private void assertMistake(String complaint, String wiring) {
        try {
            container(wiring);
            fail("made: " + wiring);
        } catch (WiringException e) {
            assertEquals(complaint, e.getMessage());
        }
    }

    // Making

    /** 3.1, 3.2, 3.3 */
    public void testAComponentIsMadeByAConstructorFromItsArguments() {
        Container container = container("{" + JOURNAL
                + " engine: { class: \"Engine\", args: [{ ref: \"pump\" }, 5] },"
                + " pump: { class: \"Part\","
                + "         args: [\"pump\", { ref: \"journal\" }] } }");

        Engine engine = (Engine) container.get("engine");
        assertEquals(5, engine.getRate());
        assertEquals("pump", engine.getPump().getName());
        assert(engine.getPump() == container.get("pump"));
        assert(engine.getPump().getJournal() == container.get("journal"));
    }

    /** 3.3 */
    public void testTextIsTurnedIntoWhatTheConstructorTakes() {
        Container container = container("{"
                + " a: { class: \"Twin\", args: [\"2000-01-31\", true] },"
                + " b: { class: \"Twin\", args: [7] },"
                + " c: { class: \"Twin\", args: [\"seven\"] } }");

        assertEquals("day 949276800000 true",
                     ((Twin) container.get("a")).getMade());
        assertEquals("number 7", ((Twin) container.get("b")).getMade());
        assertEquals("text seven", ((Twin) container.get("c")).getMade());
    }

    /** 3.4 */
    public void testAnArgumentMayBeAComponentWrittenInPlace() {
        Container container = container("{" + JOURNAL
                + " engine: { class: \"Engine\", args: ["
                + "   { class: \"Part\", args: [\"inner\", { ref: \"journal\" }] },"
                + "   5] } }");

        assertEquals("inner",
                     ((Engine) container.get("engine")).getPump().getName());
    }

    /** 3.5 */
    public void testAnArgumentMayBeAnArrayOrAList() {
        Container container = container("{" + JOURNAL
                + " a: { class: \"Part\", args: [\"a\", { ref: \"journal\" }] },"
                + " b: { class: \"Part\", args: [\"b\", { ref: \"journal\" }] },"
                + " train: { class: \"Train\", args: ["
                + "   [{ ref: \"a\" }, { ref: \"b\" }], [\"x\", 2, { ref: \"a\" }],"
                + "   [10, 20]] } }");

        Train train = (Train) container.get("train");
        assertEquals(2, train.getParts().length);
        assert(train.getParts()[1] == container.get("b"));
        assertEquals(Arrays.asList(new Object[] {"x", new Long(2),
                container.get("a")}), train.getNames());
        assertEquals(20L, train.getWeights()[1]);
    }

    /** 3.6 */
    public void testAnArgumentMayBeNull() {
        Container container = container("{"
                + " engine: { class: \"Engine\", args: [null, 5] } }");

        assert(((Engine) container.get("engine")).getPump() == null);
    }

    /** 3.7 */
    public void testAComponentMayBeMadeByAStaticMethod() {
        Container container = container("{" + JOURNAL
                + " pump: { class: \"Part\", method: \"spare\","
                + "         args: [\"pump\", { ref: \"journal\" }] } }");

        assertEquals("spare pump", ((Part) container.get("pump")).getName());
    }

    /** 3.8 */
    public void testAskingForAComponentThatIsNotThereIsAMistake() {
        Container container = container(
                "{ journal: { class: \"java.util.ArrayList\" } }");
        try {
            container.get("pump");
            fail("there was a pump");
        } catch (IllegalArgumentException e) {
            assertEquals("there is no component pump", e.getMessage());
        }
    }

    // Mistakes in the wiring

    /** 5.1 */
    public void testMistakesInTheWiringNameTheComponent() {
        assertMistake("component engine: there is no component pumps",
                "{ engine: { class: \"Engine\", args: [{ ref: \"pumps\" }, 5] } }");
        assertMistake("component pump: there is no class " + PACKAGE + "Pump",
                "{ pump: { class: \"Pump\" } }");
        assertMistake("component pump: it has no class",
                "{ pump: { args: [] } }");
        assertMistake("component pump: \"clas\" is not understood",
                "{ pump: { clas: \"Part\" } }");
        assertMistake("component pump: an object was expected,"
                + " with a class", "{ pump: \"Part\" }");
        assertMistake("component engine: argument 1 is an object with"
                + " neither a ref nor a class",
                "{ engine: { class: \"Engine\", args: [{ name: \"x\" }, 5] } }");
    }

    /** 5.2 */
    public void testArgumentsNoConstructorTakesAreAMistake() {
        assertMistake("component engine: no public constructor of " + PACKAGE
                + "Engine takes these 2 arguments",
                "{ engine: { class: \"Engine\", args: [null, \"fast\"] } }");
        assertMistake("component engine: no public constructor of " + PACKAGE
                + "Engine takes these 0 arguments",
                "{ engine: { class: \"Engine\" } }");
        assertMistake("component twin: more than one public constructor of "
                + PACKAGE + "Twin takes these 1 arguments",
                "{ twin: { class: \"Twin\", args: [\"7\"] } }");
        assertMistake("component pump: no public static method mend of "
                + PACKAGE + "Part takes these 0 arguments",
                "{ pump: { class: \"Part\", method: \"mend\" } }");
    }

    /** 5.3 */
    public void testComponentsThatNeedEachOtherAreAMistake() {
        assertMistake("components a -> b -> c -> a need each other",
                "{ a: { class: \"Engine\", args: [{ ref: \"b\" }, 1] },"
                + " b: { class: \"Engine\", args: [{ ref: \"c\" }, 1] },"
                + " c: { class: \"Engine\", args: [{ ref: \"a\" }, 1] } }");
    }

    /** 5.4 */
    public void testAConstructorThatThrowsIsReported() {
        assertMistake("component pump: java.lang.IllegalArgumentException:"
                + " no such part", "{" + JOURNAL
                + " pump: { class: \"Part\","
                + "         args: [\"unmakeable\", { ref: \"journal\" }] } }");
    }

    // Starting and stopping

    private static final String THREE = "{" + JOURNAL
            + " engine: { class: \"Engine\", args: [{ ref: \"pump\" }, 5],"
            + "           start: \"begin\", stop: \"end\" },"
            + " pump: { class: \"Part\", args: [\"pump\", { ref: \"journal\" }],"
            + "         start: \"start\", stop: \"stop\" },"
            + " zebra: { class: \"Part\", args: [\"zebra\", { ref: \"journal\" }],"
            + "          stop: \"stop\" },"
            + " after: { class: \"Part\", args: [\"after\", { ref: \"journal\" }],"
            + "          start: \"start\" } }";

    /** 4.1, 4.2 */
    public void testComponentsAreStartedAfterWhatTheyNeed() {
        Container container = container(THREE);
        assertEquals("[]", container.get("journal").toString());

        container.start();

        assertEquals("[start after, start pump, begin engine]",
                     container.get("journal").toString());
    }

    /** 4.3 */
    public void testComponentsAreStoppedInTheOppositeOrder() {
        Container container = container(THREE);
        container.start();
        List journal = (List) container.get("journal");
        journal.clear();

        container.stop();

        assertEquals("[stop zebra, end engine, stop pump]",
                     journal.toString());
        container.stop();
        assertEquals("[stop zebra, end engine, stop pump]",
                     journal.toString());
    }

    /** 4.4 */
    public void testWhenOneWillNotStartThoseStartedAreStopped() {
        Container container = container("{" + JOURNAL
                + " a: { class: \"Part\", args: [\"a\", { ref: \"journal\" }],"
                + "      start: \"start\", stop: \"stop\" },"
                + " b: { class: \"Part\", args: [\"stuck\", { ref: \"journal\" }],"
                + "      start: \"start\", stop: \"stop\" },"
                + " c: { class: \"Part\", args: [\"c\", { ref: \"journal\" }],"
                + "      start: \"start\", stop: \"stop\" } }");
        try {
            container.start();
            fail("started");
        } catch (WiringException e) {
            assertEquals("component b: could not be started:"
                         + " java.lang.IllegalStateException: will not turn",
                         e.getMessage());
        }
        assertEquals("[start a, stop a]",
                     container.get("journal").toString());
    }

    /** 4.5 */
    public void testOneThatWillNotStopDoesNotKeepTheOthersFromStopping() {
        Container container = container("{" + JOURNAL
                + " a: { class: \"Part\", args: [\"a\", { ref: \"journal\" }],"
                + "      stop: \"stop\" },"
                + " b: { class: \"Part\", args: [\"jammed\", { ref: \"journal\" }],"
                + "      stop: \"stop\" },"
                + " c: { class: \"Part\", args: [\"c\", { ref: \"journal\" }],"
                + "      stop: \"stop\" } }");
        container.start();
        try {
            container.stop();
            fail("stopped without complaint");
        } catch (WiringException e) {
            assertEquals("component b: could not be stopped:"
                         + " java.lang.IllegalStateException: will not let go",
                         e.getMessage());
        }
        assertEquals("[stop c, stop jammed, stop a]",
                     container.get("journal").toString());
    }

    /** 4.1 */
    public void testAMethodToStartOrStopByMustBeThere() {
        assertMistake("component pump: " + PACKAGE + "Part has no public"
                + " method go()", "{" + JOURNAL
                + " pump: { class: \"Part\", args: [\"p\", { ref: \"journal\" }],"
                + "         start: \"go\" } }");
    }

    // From a file

    /** 6.4 */
    public void testAContainerIsReadFromAFile() throws IOException {
        File file = new File("/tmp/container-test-" + System.currentTimeMillis());
        FileWriter writer = new FileWriter(file);
        writer.write("{ // the journal\n"
                + " journal: { class: \"java.util.ArrayList\" } }");
        writer.close();
        try {
            Container container = Container.read(file);
            assert(container.get("journal") instanceof List);
            writer = new FileWriter(file);
            writer.write("{ journal: { class: \"no.such.Class\" } }");
            writer.close();
            try {
                Container.read(file);
                fail("made");
            } catch (WiringException e) {
                assert(e.getMessage(),
                       e.getMessage().startsWith(file.getPath() + ": "));
            }
        } finally {
            file.delete();
        }
        try {
            Container.read(file);
            fail("read a file that is not there");
        } catch (WiringException e) {
            assert(e.getMessage(),
                   e.getMessage().startsWith(file.getPath() + ": "));
        }
    }
}
