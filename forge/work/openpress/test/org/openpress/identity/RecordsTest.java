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

/**
 * The claim of a person that a record made without them is
 * themselves, and the statement that two records are one person
 * (note doc/identity-2.txt, IDENT-2, 6).
 */
public class RecordsTest extends IdentityCase {

    private static final String ALAN = "1999.2/0001";

    public RecordsTest(String name) {
        super(name);
    }

    /**
     * His paper published, and Helen Cam makes a record, 1999.2/0001,
     * of its second author.
     */
    private PersonRecord made() throws Exception {
        published(his, miles);
        identities.identify(helen, now(his), "2", Identities.NEW, null,
                            "Alan N. Other");
        return identities.record(ALAN);
    }

    /**
     * Her paper published too, and its first author identified with
     * her, who is given 1999.2/0002.
     */
    private void hersToo() throws Exception {
        published(hers, eileen);
        identities.identify(helen, now(hers), "1", Identities.SUBMITTER,
                            null, null);
        scratch.run("delete from job");
    }

    /** 6.1, 6.2 */
    public void testAnAccountHolderClaimsARecordMadeWithoutThem()
            throws Exception {
        PersonRecord record = made();
        assertEquals("Alan N. Other", record.getName());
        assert(identities.isUnclaimed(record));
        assert(identities.recordClaim(record) == null);
        assert(identities.recordClaimObjection(eileen, record) == null);
        RecordClaim claim = identities.claimRecord(eileen, record);
        assertNotNull(claim);
        assertEquals("Eileen Power",
                     identities.recordClaim(record).getPersonName());
        // Nothing is joined by it.
        assertEquals("Alan N. Other", identities.person(ALAN).getName());
        assertEquals(0, rows("op_sameness"));
        // The editors of the work the record is identified in are
        // told: Helen Cam, since its submitter is not one of them.
        assertEquals(1, letters().size());
        assertEquals("record-claimed", letter(0).get("message"));
        assertEquals("Helen.Cam@example.ac.uk", letter(0).get("to"));
        assertEquals("Helen Cam", letter(0).get("name"));
        assertEquals("Eileen Power", letter(0).get("claimant"));
        assertEquals("Alan N. Other", letter(0).get("record"));
        assertEquals(ALAN, letter(0).get("person"));
        assert(identities.claimRecord(null, record) == null);
        assert(identities.record("1999.2/0042") == null);
    }

    /** 6.1 */
    public void testWhatRecordMayNotBeClaimed() throws Exception {
        PersonRecord record = made();
        identities.identify(helen, now(his), "1", Identities.SUBMITTER,
                            null, null);
        // The record of somebody who signs in is theirs.
        PersonRecord ofMiles = identities.record("1999.2/0002");
        assert(!identities.isUnclaimed(ofMiles));
        // She may still say it is her, and he would answer (IDENT-3,
        // 5.1, 5.2).
        assert(identities.recordClaimObjection(eileen, ofMiles) == null);
        assertEquals("This record is yours already.",
                     identities.recordClaimObjection(miles, ofMiles));
        // He and the record are two authors of one article.
        assertEquals("You and this record are both authors of one"
                     + " article.",
                     identities.recordClaimObjection(miles, record));
        identities.claimRecord(eileen, record);
        assertEquals("You have said so already; the editors have yet to"
                     + " answer.",
                     identities.recordClaimObjection(eileen, record));
        assertEquals("Somebody has said this record is them; the editors"
                     + " have yet to answer.",
                     identities.recordClaimObjection(helen, record));
        try {
            identities.claimRecord(helen, record);
            fail("claimed all the same");
        } catch (IllegalArgumentException e) {
            assertEquals(1, rows("op_record_claim"));
        }
    }

    /** 6.2, 6.3 */
    public void testAnEditorConfirmsAndTheTwoAreOnePerson()
            throws Exception {
        PersonRecord record = made();
        hersToo();
        identities.claimRecord(eileen, record);
        scratch.run("delete from job");
        assert(identities.mayAnswerRecordClaim(helen, record));
        // Not the claimant, nor whoever edits no work it stands in.
        assert(!identities.mayAnswerRecordClaim(eileen, record));
        assert(!identities.mayAnswerRecordClaim(miles, record));
        assert(!identities.mayAnswerRecordClaim(null, record));
        assert(identities.answerRecordClaim(miles, record, true) == null);
        assert(identities.confirmationObjection(record) == null);
        RecordClaim answered = identities.answerRecordClaim(helen, record,
                                                            true);
        assertNotNull(answered);
        assertEquals("confirmed", answered.getOutcome());
        assertEquals(1, rows("op_sameness"));
        // Both handles lead to the one person, by the earlier,
        PersonRecord one = identities.person(ALAN);
        assertEquals(eileen.getPersonNo(), one.getPersonNo());
        assertEquals("Eileen Power", one.getName());
        assertEquals(ALAN, one.getHandle());
        assertEquals(1, one.getOtherHandles().size());
        assertEquals("1999.2/0002", one.getOtherHandles().get(0));
        PersonRecord other = identities.person("1999.2/0002");
        assertEquals(eileen.getPersonNo(), other.getPersonNo());
        assertEquals(ALAN, other.getHandle());
        // who is listed with what both were identified with,
        assertEquals(2, identities.articlesOf(one).size());
        // and stands in his byline.
        Attribution second = attribution(his, 2);
        assertEquals(eileen.getPersonNo(), second.getPersonNo().intValue());
        assertEquals("Eileen Power", second.getPersonName());
        assertEquals(ALAN, second.getHandle());
        // The record is still the record the handle was given to.
        assertEquals("Alan N. Other", identities.record(ALAN).getName());
        assert(!identities.isUnclaimed(identities.record(ALAN)));
        assertEquals("This record is yours already.",
                     identities.recordClaimObjection(eileen, record));
        assert(identities.recordClaim(record) == null);
        // The claimant is told.
        assertEquals(1, letters().size());
        assertEquals("record-claim-answered", letter(0).get("message"));
        assertEquals("Eileen.Power@example.ac.uk", letter(0).get("to"));
        assertEquals("Eileen Power", letter(0).get("name"));
        assertEquals("confirmed", letter(0).get("outcome"));
        assertEquals("Alan N. Other", letter(0).get("record"));
        assertEquals(ALAN, letter(0).get("person"));
    }

    /** 6.3 */
    public void testWhatIsDoneAfterwardsIsOfTheOnePerson()
            throws Exception {
        PersonRecord record = made();
        hersToo();
        identities.claimRecord(eileen, record);
        identities.answerRecordClaim(helen, record, true);
        // By the handle of the record she is the first author of her
        // own paper already, and cannot be its second as well.
        assertEquals("That person is identified with another author of"
                     + " this article.",
                     identities.objections(now(hers), "2", Identities.HANDLE,
                             ALAN, null).get("who"));
        // What names the record names her: she may object to it.
        assert(identities.mayNotObject(eileen, now(his), "2") == null);
        // No second handle is given her for it.
        assertEquals(2, rows("op_person_handle"));
    }

    /** 6.2 */
    public void testAnEditorDeclines() throws Exception {
        PersonRecord record = made();
        identities.claimRecord(eileen, record);
        scratch.run("delete from job");
        RecordClaim answered = identities.answerRecordClaim(helen, record,
                                                            false);
        assertEquals("declined", answered.getOutcome());
        assertEquals(0, rows("op_sameness"));
        assertEquals("Alan N. Other", identities.person(ALAN).getName());
        assert(identities.isUnclaimed(record));
        assertEquals(1, letters().size());
        assertEquals("record-claim-answered", letter(0).get("message"));
        assertEquals("declined", letter(0).get("outcome"));
        assert(letter(0).get("person") == null);
        assertEquals("The editors have declined this before; please write"
                     + " to them.",
                     identities.recordClaimObjection(eileen, record));
        assert(identities.recordClaimObjection(helen, record) == null);
        // Nothing waits to be answered again.
        assert(identities.answerRecordClaim(helen, record, true) == null);
    }

    /** 6.1 */
    public void testOnePersonDoesNotComeToStandTwiceInAByline()
            throws Exception {
        PersonRecord record = made();
        hersToo();
        identities.claimRecord(eileen, record);
        // Since she claimed, she has been made the first author of
        // the article whose second the record is.
        identities.identify(helen, now(his), "1", Identities.HANDLE,
                            "1999.2/0002", null);
        assertEquals("The claimant and this record are both authors of one"
                     + " article.",
                     identities.confirmationObjection(record));
        try {
            identities.answerRecordClaim(helen, record, true);
            fail("joined all the same");
        } catch (IllegalArgumentException e) {
            assertEquals(0, rows("op_sameness"));
            assertEquals(0, rows("op_record_claim_outcome"));
        }
    }

    /** 6.2 */
    public void testNothingOfItIsEverChanged() throws Exception {
        PersonRecord record = made();
        identities.claimRecord(eileen, record);
        identities.answerRecordClaim(helen, record, true);
        assertNeverChanged("op_record_claim");
        assertNeverChanged("op_sameness");
        try {
            scratch.run("delete from op_record_claim_outcome");
            fail("deleted");
        } catch (Exception e) {
            assert(e.toString(), e.toString().indexOf(
                    "nothing_stored_is_ever_changed") >= 0);
        }
    }
}
