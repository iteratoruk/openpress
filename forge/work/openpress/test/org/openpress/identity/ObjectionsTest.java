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
package org.openpress.identity;

import java.util.Map;

/**
 * The objection of a person that an identification of them is
 * wrong, and the answer of the editors (note doc/identity-2.txt,
 * IDENT-2, 5).
 */
public class ObjectionsTest extends IdentityCase {

    public ObjectionsTest(String name) {
        super(name);
    }

    /** His paper published, and Helen Cam says its first author is he. */
    private void identified() throws Exception {
        published(his, miles);
        identities.identify(helen, now(his), "1", Identities.SUBMITTER,
                            null, null);
    }

    private int listed() {
        return identities.articlesOf(identities.person("1999.2/0001")).size();
    }

    /** 5.6; IDENT-1, 4.7 */
    public void testTheLetterOfIdentificationSaysWhichName()
            throws Exception {
        identified();
        assertEquals("person-identified", letter(0).get("message"));
        assertEquals("1", String.valueOf(letter(0).get("place")));
    }

    /** 5.1, 5.3 */
    public void testAnIdentifiedPersonObjects() throws Exception {
        published(his, miles);
        assertEquals("You are not identified with this author.",
                     identities.mayNotObject(miles, now(his), "1"));
        identities.identify(helen, now(his), "1", Identities.SUBMITTER,
                            null, null);
        scratch.run("delete from job");
        assert(identities.mayNotObject(miles, now(his), "1") == null);
        assertEquals("You are not identified with this author.",
                     identities.mayNotObject(eileen, now(his), "1"));
        assertEquals("You are not identified with this author.",
                     identities.mayNotObject(miles, now(his), "2"));
        assertEquals("This article has no author at that place.",
                     identities.mayNotObject(miles, now(his), "9"));
        assert(identities.objectionAt(now(his), "1") == null);
        Objection made = identities.object(miles, now(his), "1",
                                           " It was my brother. ");
        assertNotNull(made);
        Objection open = attribution(his, 1).getObjection();
        assertEquals("It was my brother.", open.getWords());
        assertEquals(miles.getPersonNo(), open.getPersonNo());
        assert(identities.objectionAt(now(his), "1").getOutcome() == null);
        // The editors of the work are told, and not what was written.
        assertEquals(1, letters().size());
        assertEquals("identification-objected", letter(0).get("message"));
        assertEquals("Helen.Cam@example.ac.uk", letter(0).get("to"));
        assertEquals("Helen Cam", letter(0).get("name"));
        assertEquals("Miles McCarthy", letter(0).get("person"));
        assertEquals("M. McCarthy", letter(0).get("written"));
        assertEquals("The Speculative Public", letter(0).get("title"));
        assertEquals("1999.1/0001", letter(0).get("handle"));
        assert(letter(0).get("words") == null);
        // Once for an identification.
        assertEquals("You have said so already; the editors have yet to"
                     + " answer.",
                     identities.mayNotObject(miles, now(his), "1"));
        try {
            identities.object(miles, now(his), "1", null);
            fail("objected twice");
        } catch (IllegalArgumentException e) {
            assertEquals(1, rows("op_objection"));
        }
        assert(identities.object(null, now(his), "1", null) == null);
    }

    /** 5.1 */
    public void testWordsMayBeLackingButNotLong() throws Exception {
        identified();
        assertEquals(0, identities.wordsObjections(null).size());
        assertEquals(0, identities.wordsObjections("  ").size());
        StringBuffer words = new StringBuffer();
        while (words.length() < 1000) {
            words.append("0123456789");
        }
        assertEquals(0, identities.wordsObjections(words.toString()).size());
        assertEquals("That is too long for us: 1,000 characters is the"
                     + " most.", identities.wordsObjections(words + "x")
                             .get("words"));
        try {
            identities.object(miles, now(his), "1", words + "x");
            fail("taken all the same");
        } catch (IllegalArgumentException e) {
            assertEquals(0, rows("op_objection"));
        }
        identities.object(miles, now(his), "1", "  ");
        assert(attribution(his, 1).getObjection().getWords() == null);
    }

    /** 5.2 */
    public void testFromTheObjectionTheIdentificationIsNotShown()
            throws Exception {
        identified();
        assert(attribution(his, 1).isShown());
        assertEquals(1, listed());
        identities.object(miles, now(his), "1", null);
        Attribution first = attribution(his, 1);
        // It stands, for the editors to answer, and is not shown.
        assertEquals("Miles McCarthy", first.getPersonName());
        assert(!first.isShown());
        assertEquals(0, listed());
        // Nor is the name anybody's to claim meanwhile.
        assertEquals("This author is identified with a person already.",
                     identities.claimObjection(eileen, now(his), "1"));
    }

    /** 5.3, 5.4 */
    public void testToChooseNobodySetsItAside() throws Exception {
        identified();
        identities.object(miles, now(his), "1", null);
        scratch.run("delete from job");
        assertNotNull(identities.identify(helen, now(his), "1",
                Identities.NOBODY, null, null));
        assert(attribution(his, 1).getPersonNo() == null);
        assert(attribution(his, 1).getObjection() == null);
        assertEquals(0, listed());
        assertEquals("set aside", scratch.found(
                "select outcome from op_objection_outcome"));
        assertEquals(1, letters().size());
        assertEquals("objection-answered", letter(0).get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter(0).get("to"));
        assertEquals("Miles McCarthy", letter(0).get("name"));
        assertEquals("set aside", letter(0).get("outcome"));
        assertEquals("M. McCarthy", letter(0).get("written"));
        assertEquals("1999.1/0001", letter(0).get("handle"));
        assert(letter(0).get("reason") == null);
    }

    /** 5.3 */
    public void testToIdentifySomebodyElseSetsItAside() throws Exception {
        identified();
        identities.object(miles, now(his), "1", null);
        scratch.run("delete from job");
        // To say again that it is he is not an answer.
        assertEquals("This author is identified with that person already.",
                     identities.objections(now(his), "1",
                             Identities.SUBMITTER, null, null).get("who"));
        identities.identify(helen, now(his), "1", Identities.NEW, null,
                            "Michael McCarthy");
        Attribution first = attribution(his, 1);
        assertEquals("Michael McCarthy", first.getPersonName());
        assert(first.isShown());
        assertEquals("set aside", scratch.found(
                "select outcome from op_objection_outcome"));
        assertEquals(1, letters().size());
        assertEquals("objection-answered", letter(0).get("message"));
    }

    /** 5.3, 5.4 */
    public void testAnEditorUpholdsItWithAReason() throws Exception {
        identified();
        Map wrong = identities.upholdObjections(now(his), "1", "Because.");
        assertEquals("Nobody has objected to this identification.",
                     wrong.get("who"));
        identities.object(miles, now(his), "1", null);
        scratch.run("delete from job");
        wrong = identities.upholdObjections(now(his), "1", "  ");
        assertEquals("Please give the reason, which the person is told.",
                     wrong.get("reason"));
        assertEquals(0, identities.upholdObjections(now(his), "1",
                                                    "Because.").size());
        // Its submitter is not one of its editors.
        assert(identities.uphold(miles, now(his), "1", "Because.") == null);
        try {
            identities.uphold(helen, now(his), "1", "");
            fail("upheld without a reason");
        } catch (IllegalArgumentException e) {
            assertEquals(0, rows("op_objection_outcome"));
        }
        Objection answered = identities.uphold(helen, now(his), "1",
                " He signed the terms of publication himself. ");
        assertNotNull(answered);
        // It is shown again,
        assert(attribution(his, 1).isShown());
        assert(attribution(his, 1).getObjection() == null);
        assertEquals(1, listed());
        Objection kept = identities.objectionAt(now(his), "1");
        assertEquals("upheld", kept.getOutcome());
        assertEquals("He signed the terms of publication himself.",
                     kept.getReason());
        // the person is told why,
        assertEquals(1, letters().size());
        assertEquals("objection-answered", letter(0).get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter(0).get("to"));
        assertEquals("upheld", letter(0).get("outcome"));
        assertEquals("He signed the terms of publication himself.",
                     letter(0).get("reason"));
        // and cannot object again here.
        assertEquals("The editors have upheld this; please write to them.",
                     identities.mayNotObject(miles, now(his), "1"));
    }

    /** 5.5 */
    public void testAnObjectionAndItsAnswerAreNeverChanged()
            throws Exception {
        identified();
        identities.object(miles, now(his), "1", null);
        identities.uphold(helen, now(his), "1", "Because.");
        assertNeverChanged("op_objection");
        try {
            scratch.run("delete from op_objection_outcome");
            fail("deleted");
        } catch (Exception e) {
            assert(e.toString(), e.toString().indexOf(
                    "nothing_stored_is_ever_changed") >= 0);
        }
    }
}
