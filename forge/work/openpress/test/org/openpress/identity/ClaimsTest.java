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
 * What a person claims of a name in the byline of a published
 * article, and how the editors answer (note doc/identity-2.txt,
 * IDENT-2, 4).
 */
public class ClaimsTest extends IdentityCase {

    public ClaimsTest(String name) {
        super(name);
    }

    /** 4.1, 4.2 */
    public void testAPersonClaimsANameThatStandsWithNobody()
            throws Exception {
        assert(identities.claim(eileen, now(his), "2") == null);
        published(his, miles);
        assert(identities.claimObjection(eileen, now(his), "2") == null);
        Claim made = identities.claim(eileen, now(his), "2");
        assertNotNull(made);
        Attribution second = attribution(his, 2);
        assertEquals("Eileen Power", second.getClaim().getPersonName());
        assertEquals(eileen.getPersonNo(), second.getClaim().getPersonNo());
        // It identifies nobody.
        assert(second.getPersonNo() == null);
        assertEquals(0, rows("op_identification"));
        assertEquals(0, rows("op_person_handle"));
        assert(attribution(his, 1).getClaim() == null);
        // The editors of the work are told: Helen Cam, since its
        // submitter is not one of them.
        assertEquals(1, letters().size());
        assertEquals("claim-made", letter(0).get("message"));
        assertEquals("Helen.Cam@example.ac.uk", letter(0).get("to"));
        assertEquals("Helen Cam", letter(0).get("name"));
        assertEquals("Eileen Power", letter(0).get("claimant"));
        assertEquals("A. N. Other", letter(0).get("written"));
        assertEquals("The Speculative Public", letter(0).get("title"));
        assertEquals("The Stubbs Review", letter(0).get("journal"));
        assertEquals("1999.1/0001", letter(0).get("handle"));
        assert(identities.claim(null, now(his), "1") == null);
    }

    /** 4.1 */
    public void testWhatMayNotBeClaimed() throws Exception {
        published(his, miles);
        assertEquals("This article has no author at that place.",
                     identities.claimObjection(eileen, now(his), "9"));
        identities.identify(helen, now(his), "1", Identities.SUBMITTER,
                            null, null);
        assertEquals("This author is identified with a person already.",
                     identities.claimObjection(eileen, now(his), "1"));
        assertEquals("You are identified with another author of this"
                     + " article.",
                     identities.claimObjection(miles, now(his), "2"));
        identities.claim(eileen, now(his), "2");
        assertEquals("You have said so already; the editors have yet to"
                     + " answer.",
                     identities.claimObjection(eileen, now(his), "2"));
        assertEquals("Somebody has said this author is them; the editors"
                     + " have yet to answer.",
                     identities.claimObjection(helen, now(his), "2"));
        try {
            identities.claim(helen, now(his), "2");
            fail("claimed all the same");
        } catch (IllegalArgumentException e) {
            assertEquals(1, rows("op_claim"));
        }
    }

    /** 4.1 */
    public void testOneClaimAnArticleWaits() throws Exception {
        published(his, miles);
        identities.claim(eileen, now(his), "2");
        assertEquals("You have said that another author of this article"
                     + " is you.",
                     identities.claimObjection(eileen, now(his), "1"));
    }

    /** 4.3 */
    public void testAnEditorConfirmsByIdentifyingTheClaimant()
            throws Exception {
        published(his, miles);
        Map wrong = identities.objections(now(his), "2",
                Identities.CLAIMANT, null, null);
        assertEquals("Nobody has said this author is them.",
                     wrong.get("who"));
        identities.claim(eileen, now(his), "2");
        scratch.run("delete from job");
        assertNotNull(identities.identify(helen, now(his), "2",
                Identities.CLAIMANT, null, null));
        Attribution second = attribution(his, 2);
        assertEquals("Eileen Power", second.getPersonName());
        // Who had no handle is given one.
        assertEquals("1999.2/0001", second.getHandle());
        assert(second.getClaim() == null);
        assertEquals("confirmed",
                     scratch.found("select outcome from op_claim_outcome"));
        // One letter, and it is the answer.
        assertEquals(1, letters().size());
        assertEquals("claim-answered", letter(0).get("message"));
        assertEquals("Eileen.Power@example.ac.uk", letter(0).get("to"));
        assertEquals("Eileen Power", letter(0).get("name"));
        assertEquals("confirmed", letter(0).get("outcome"));
        assertEquals("A. N. Other", letter(0).get("written"));
        assertEquals("The Speculative Public", letter(0).get("title"));
        assertEquals("1999.1/0001", letter(0).get("handle"));
        assertEquals("1999.2/0001", letter(0).get("person"));
    }

    /** 4.3 */
    public void testToChooseNobodyDeclines() throws Exception {
        published(his, miles);
        identities.claim(eileen, now(his), "2");
        scratch.run("delete from job");
        // Nobody stands there, and to say so again is the answer.
        assertEquals(0, identities.objections(now(his), "2",
                Identities.NOBODY, null, null).size());
        assertNotNull(identities.identify(helen, now(his), "2",
                Identities.NOBODY, null, null));
        assert(attribution(his, 2).getClaim() == null);
        assert(attribution(his, 2).getPersonNo() == null);
        assertEquals("declined",
                     scratch.found("select outcome from op_claim_outcome"));
        assertEquals(1, letters().size());
        assertEquals("claim-answered", letter(0).get("message"));
        assertEquals("declined", letter(0).get("outcome"));
        assertEquals("Eileen.Power@example.ac.uk", letter(0).get("to"));
        assert(letter(0).get("person") == null);
        assertEquals("The editors have declined this before; please write"
                     + " to them.",
                     identities.claimObjection(eileen, now(his), "2"));
        // Somebody else may claim it yet.
        assert(identities.claimObjection(helen, now(his), "2") == null);
    }

    /** 4.3 */
    public void testToIdentifySomebodyElseDeclines() throws Exception {
        published(hers, eileen);
        identities.claim(miles, now(hers), "2");
        scratch.run("delete from job");
        identities.identify(helen, now(hers), "2", Identities.NEW, null,
                            "Alan N. Other");
        assertEquals("Alan N. Other", attribution(hers, 2).getPersonName());
        assertEquals("declined",
                     scratch.found("select outcome from op_claim_outcome"));
        // The new person has no account to write to.
        assertEquals(1, letters().size());
        assertEquals("claim-answered", letter(0).get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter(0).get("to"));
        assertEquals("declined", letter(0).get("outcome"));
    }

    /** 4.4 */
    public void testAClaimAndItsAnswerAreNeverChanged() throws Exception {
        published(his, miles);
        identities.claim(eileen, now(his), "2");
        identities.identify(helen, now(his), "2", Identities.CLAIMANT,
                            null, null);
        assertNeverChanged("op_claim");
        try {
            scratch.run("delete from op_claim_outcome");
            fail("deleted");
        } catch (Exception e) {
            assert(e.toString(), e.toString().indexOf(
                    "nothing_stored_is_ever_changed") >= 0);
        }
    }
}
