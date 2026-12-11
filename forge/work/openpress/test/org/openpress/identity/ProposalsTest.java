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

import java.util.List;
import java.util.Map;

import org.openpress.journal.Revisions;
import org.openpress.work.Manuscript;

/**
 * What the submitter of a paper proposes of its authors (note
 * doc/identity-2.txt, IDENT-2, 3).
 */
public class ProposalsTest extends IdentityCase {

    public ProposalsTest(String name) {
        super(name);
    }

    private Attribution proposed(int place) {
        return (Attribution) identities.proposed(now(his)).get(place - 1);
    }

    /** 3.1 */
    public void testTheSubmitterProposesOnceThePaperIsAccepted()
            throws Exception {
        assert(!identities.mayPropose(miles, now(his)));
        assert(identities.propose(miles, now(his), "1",
                Identities.SUBMITTER, null, null) == null);
        accepted(his);
        assert(identities.mayPropose(miles, now(his)));
        assert(!identities.mayPropose(helen, now(his)));
        assert(!identities.mayPropose(eileen, now(his)));
        assert(!identities.mayPropose(null, now(his)));
        assert(identities.propose(helen, now(his), "1",
                Identities.SUBMITTER, null, null) == null);
        press(his, miles);
        assert(identities.mayPropose(miles, now(his)));
        assertEquals(0, rows("op_proposal"));
    }

    /** 3.2, 3.5 */
    public void testAProposalIsOfANameAndIdentifiesNobody()
            throws Exception {
        accepted(his);
        int persons = rows("op_person");
        assertEquals(2, identities.proposed(now(his)).size());
        assertEquals("M. McCarthy", proposed(1).getName());
        assert(proposed(1).getProposal() == null);
        Proposal made = identities.propose(miles, now(his), "1",
                Identities.SUBMITTER, null, null);
        assertNotNull(made);
        assertEquals(Identities.SUBMITTER, proposed(1).getProposal().getWho());
        assertEquals("Miles McCarthy",
                     proposed(1).getProposal().getPersonName());
        assert(proposed(1).getProposal().getHandle() == null);
        assert(proposed(2).getProposal() == null);
        identities.propose(miles, now(his), "2", Identities.NEW, null,
                           " Alan N. Other ");
        assertEquals(Identities.NEW, proposed(2).getProposal().getWho());
        assertEquals("Alan N. Other", proposed(2).getProposal().getName());
        // Nobody is identified, made, given a handle or written to.
        assertEquals(0, rows("op_identification"));
        assertEquals(0, rows("op_person_handle"));
        assertEquals(persons, rows("op_person"));
        assertEquals(0, letters().size());
    }

    /** 3.2 */
    public void testThePersonOfAHandleIsProposed() throws Exception {
        published(hers, eileen);
        identities.identify(helen, now(hers), "1", Identities.SUBMITTER,
                            null, null);
        accepted(his);
        identities.propose(miles, now(his), "2", Identities.HANDLE,
                           " 1999.2/0001 ", null);
        assertEquals(Identities.HANDLE, proposed(2).getProposal().getWho());
        assertEquals("Eileen Power",
                     proposed(2).getProposal().getPersonName());
        assertEquals("1999.2/0001", proposed(2).getProposal().getHandle());
    }

    /** 3.3 */
    public void testTheLatestProposalOfANameStands() throws Exception {
        accepted(his);
        identities.propose(miles, now(his), "2", Identities.NEW, null,
                           "Alan Other");
        identities.propose(miles, now(his), "2", Identities.SUBMITTER,
                           null, null);
        assertEquals(Identities.SUBMITTER, proposed(2).getProposal().getWho());
        identities.propose(miles, now(his), "2", Identities.NOBODY,
                           null, null);
        assert(proposed(2).getProposal() == null);
        assertEquals(3, rows("op_proposal"));
        assertNeverChanged("op_proposal");
    }

    /** 3.3 */
    public void testAFinalCopyIsAnotherRevision() throws Exception {
        accepted(his);
        identities.propose(miles, now(his), "1", Identities.SUBMITTER,
                           null, null);
        Manuscript again = paper("The Speculative Public", "Miles McCarthy");
        assertNotNull(new Revisions(scratch.database(), works).revise(
                miles, now(his), again, null));
        assertEquals("Miles McCarthy", proposed(1).getName());
        assertEquals(2, proposed(1).getRevisionNo());
        assert(proposed(1).getProposal() == null);
    }

    /** 3.4 */
    public void testWhatWillNotDoIsRefused() throws Exception {
        accepted(his);
        Map wrong = identities.proposalObjections(now(his), "9",
                Identities.SUBMITTER, null, null);
        assertEquals("This paper has no author at that place.",
                     wrong.get("place"));
        wrong = identities.proposalObjections(now(his), "1",
                Identities.HANDLE, "1999.2/0042", null);
        assertEquals("No person here has that handle.", wrong.get("handle"));
        wrong = identities.proposalObjections(now(his), "1",
                Identities.NEW, null, "  ");
        assertEquals("Please write the person's name.", wrong.get("name"));
        wrong = identities.proposalObjections(now(his), "1", "somebody",
                                              null, null);
        assertEquals("Please say who this author is.", wrong.get("who"));
        wrong = identities.proposalObjections(now(his), "1",
                Identities.NOBODY, null, null);
        assertEquals("Nothing is proposed for this author as it is.",
                     wrong.get("who"));
        assertEquals(0, identities.proposalObjections(now(his), "1",
                Identities.SUBMITTER, null, null).size());
        identities.propose(miles, now(his), "1", Identities.SUBMITTER,
                           null, null);
        wrong = identities.proposalObjections(now(his), "1",
                Identities.SUBMITTER, null, null);
        assertEquals("That is what you have proposed already.",
                     wrong.get("who"));
        wrong = identities.proposalObjections(now(his), "2",
                Identities.SUBMITTER, null, null);
        assertEquals("You have proposed that person for another author"
                     + " of this paper.", wrong.get("who"));
        identities.propose(miles, now(his), "2", Identities.NEW, null,
                           "Alan Other");
        wrong = identities.proposalObjections(now(his), "2",
                Identities.NEW, null, "Alan Other ");
        assertEquals("That is what you have proposed already.",
                     wrong.get("who"));
        try {
            identities.propose(miles, now(his), "2", Identities.SUBMITTER,
                               null, null);
            fail("proposed all the same");
        } catch (IllegalArgumentException e) {
            assertEquals(2, rows("op_proposal"));
        }
    }

    /** 3.5 */
    public void testTheEditorsAreShownWhatIsProposed() throws Exception {
        accepted(his);
        identities.propose(miles, now(his), "1", Identities.SUBMITTER,
                           null, null);
        press(his, miles);
        // Proposed after it was published, too.
        identities.propose(miles, now(his), "2", Identities.NEW, null,
                           "Alan N. Other");
        List attributions = identities.attributions(now(his));
        Attribution first = (Attribution) attributions.get(0);
        assertEquals(Identities.SUBMITTER, first.getProposal().getWho());
        assert(first.getPersonNo() == null);
        assertEquals("Alan N. Other", ((Attribution) attributions.get(1))
                .getProposal().getName());
    }
}
