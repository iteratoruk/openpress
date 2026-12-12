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

import org.openpress.account.Account;
import org.openpress.journal.JournalsTest;
import org.openpress.work.Work;

/**
 * Records that are one person and that are not: the statements of
 * an editor, of the holder of two accounts and of the press, and
 * the statement that takes one back (note doc/identity-3.txt,
 * IDENT-3).
 */
public class SamenessTest extends IdentityCase {

    private static final String FIRST = "1999.2/0001";
    private static final String SECOND = "1999.2/0002";
    private static final String THIRD = "1999.2/0003";

    public SamenessTest(String name) {
        super(name);
    }

    /**
     * Both papers published, and Helen Cam makes a record of the
     * second author of each: Alan N. Other, 1999.2/0001, of his,
     * and A. N. Other, 1999.2/0002, of hers.
     */
    private void twoRecords() throws Exception {
        published(his, miles);
        published(hers, eileen);
        identities.identify(helen, now(his), "2", Identities.NEW, null,
                            "Alan N. Other");
        identities.identify(helen, now(hers), "2", Identities.NEW, null,
                            "A. N. Other");
    }

    /**
     * A third paper, of Eileen Power's, published, whose second
     * author nobody is identified with yet.
     */
    private Work third() throws Exception {
        Work third = submissions.submit(eileen, "stubbs",
                paper("The Wool Trade", "Eileen Power"));
        published(third, eileen);
        return third;
    }

    private Sameness standing(String handle, int n) {
        return (Sameness) identities.sameness(identities.person(handle))
                .get(n);
    }

    /** 3.1, 3.4, 3.5, 4.1, 4.3 */
    public void testAnEditorStatesThatTwoRecordsAreOnePerson()
            throws Exception {
        twoRecords();
        scratch.run("delete from job");
        PersonRecord alan = identities.record(FIRST);
        assert(identities.mayJoin(helen, alan));
        // Not whoever edits nothing it stands in: Miles McCarthy
        // sent that paper in.
        assert(!identities.mayJoin(miles, alan));
        assert(!identities.mayJoin(eileen, alan));
        assert(!identities.mayJoin(null, alan));
        assert(identities.join(eileen, alan, SECOND) == null);
        assert(identities.joinObjection(helen, alan, SECOND) == null);
        Sameness same = identities.join(helen, alan, " " + SECOND + " ");
        assertNotNull(same);
        assertEquals(1, rows("op_sameness"));
        // One page, headed by the record of the earlier handle, with
        // the other name and the other handle beneath.
        PersonRecord one = identities.person(SECOND);
        assertEquals("Alan N. Other", one.getName());
        assertEquals(FIRST, one.getHandle());
        assertEquals(1, one.getOtherHandles().size());
        assertEquals(SECOND, one.getOtherHandles().get(0));
        assertEquals(1, one.getOtherNames().size());
        assertEquals("A. N. Other", one.getOtherNames().get(0));
        assertEquals(2, identities.articlesOf(one).size());
        assertEquals(FIRST, attribution(hers, 2).getHandle());
        // The statement as it is shown.
        List standing = identities.sameness(one);
        assertEquals(1, standing.size());
        Sameness shown = (Sameness) standing.get(0);
        assertEquals(same.getStatementNo(), shown.getStatementNo());
        assertEquals("editor", shown.getGround());
        assertEquals("Alan N. Other", shown.getOneName());
        assertEquals(FIRST, shown.getOneHandle());
        assertEquals("A. N. Other", shown.getOtherName());
        assertEquals(SECOND, shown.getOtherHandle());
        assertEquals("Helen Cam", shown.getMadeByName());
        // Neither has an address: nobody is written to.
        assertEquals(0, letters().size());
    }

    /** 4.2, 3.7 */
    public void testWhatAnEditorMayNotJoin() throws Exception {
        twoRecords();
        PersonRecord alan = identities.record(FIRST);
        assertEquals("Please give the handle of the other record.",
                     identities.joinObjection(helen, alan, " "));
        assertEquals("No person here has that handle.",
                     identities.joinObjection(helen, alan, "1999.2/0042"));
        assertEquals("They are one person already.",
                     identities.joinObjection(helen, alan, FIRST));
        // Miles McCarthy has an account, and is given 1999.2/0003.
        identities.identify(helen, now(his), "1", Identities.SUBMITTER,
                            null, null);
        assertEquals("That is the record of somebody who has an account;"
                     + " only they can say that it is also this person.",
                     identities.joinObjection(helen, alan, THIRD));
        assert(!identities.mayJoin(helen, identities.record(THIRD)));
        // He edits her paper and not his own: a work of the one
        // record and none of the other.
        PersonRecord other = identities.record(SECOND);
        assert(identities.mayJoin(miles, other));
        assertEquals("You edit nothing that record is identified with;"
                     + " please write to the press.",
                     identities.joinObjection(miles, other, FIRST));
        // Two authors of one article are two people.
        identities.identify(helen, now(hers), "1", Identities.NEW, null,
                            "E. Power");
        assertEquals("They are both authors of one article.",
                     identities.joinObjection(helen, other, "1999.2/0004"));
        try {
            identities.join(helen, other, "1999.2/0004");
            fail("joined all the same");
        } catch (IllegalArgumentException e) {
            assertEquals(0, rows("op_sameness"));
        }
    }

    /** 3.3, 7.1, 7.2, 7.4 */
    public void testSamenessIsFollowedFromRecordToRecord()
            throws Exception {
        twoRecords();
        identities.identify(helen, now(third()), "2", Identities.NEW, null,
                            "Alan Other");
        identities.join(helen, identities.record(FIRST), SECOND);
        identities.join(helen, identities.record(SECOND), THIRD);
        PersonRecord one = identities.person(THIRD);
        assertEquals(FIRST, one.getHandle());
        assertEquals("Alan N. Other", one.getName());
        assertEquals(2, one.getOtherHandles().size());
        assertEquals(2, one.getOtherNames().size());
        assertEquals(3, identities.articlesOf(one).size());
        assertEquals(2, identities.sameness(one).size());
        // The first and the third are one though no statement names
        // the two.
        assertEquals("They are one person already.",
                     identities.joinObjection(helen,
                             identities.record(FIRST), THIRD));
        // The first statement is taken back: the first record is by
        // itself again and the other two are one still.
        int first = standing(FIRST, 0).getStatementNo();
        assert(identities.mayPart(helen, first));
        assert(!identities.mayPart(eileen, first));
        assert(!identities.mayPart(null, first));
        assert(identities.part(eileen, first) == null);
        assertNotNull(identities.part(helen, first));
        assertEquals(1, rows("op_difference"));
        assertEquals(2, rows("op_sameness"));
        PersonRecord alone = identities.person(FIRST);
        assertEquals(0, alone.getOtherHandles().size());
        assertEquals(0, alone.getOtherNames().size());
        assertEquals(1, identities.articlesOf(alone).size());
        PersonRecord rest = identities.person(THIRD);
        assertEquals(SECOND, rest.getHandle());
        assertEquals("A. N. Other", rest.getName());
        assertEquals(2, identities.articlesOf(rest).size());
        // Not twice,
        assert(!identities.mayPart(helen, first));
        assert(identities.part(helen, first) == null);
        // but they may be stated to be one person again.
        assertNotNull(identities.join(helen, identities.record(FIRST),
                                      THIRD));
        assertEquals(2, identities.person(FIRST).getOtherHandles().size());
    }

    /** 3.6, 3.7, 7.4 */
    public void testWhatWasSaidOfARecordStaysWithIt() throws Exception {
        twoRecords();
        Work third = third();
        identities.join(helen, identities.record(FIRST), SECOND);
        // By either handle they are the second author of his paper
        // already, and cannot be its first as well.
        assertEquals("That person is identified with another author of"
                     + " this article.",
                     identities.objections(now(his), "1", Identities.HANDLE,
                             SECOND, null).get("who"));
        // The second author of the third paper is identified by the
        // later handle, and shown as the one person.
        identities.identify(helen, now(third), "2", Identities.HANDLE,
                            SECOND, null);
        assertEquals(FIRST, attribution(third, 2).getHandle());
        assertEquals("Alan N. Other", attribution(third, 2).getPersonName());
        // Parted, the record that was named has it.
        identities.part(helen, standing(FIRST, 0).getStatementNo());
        assertEquals(SECOND, attribution(third, 2).getHandle());
        assertEquals("A. N. Other", attribution(third, 2).getPersonName());
        assertEquals(1, identities.articlesOf(
                identities.person(FIRST)).size());
        assertEquals(2, identities.articlesOf(
                identities.person(SECOND)).size());
    }

    /** 7.2, 7.3 */
    public void testAClaimConfirmedIsTakenBackByAnEditor()
            throws Exception {
        published(his, miles);
        identities.identify(helen, now(his), "2", Identities.NEW, null,
                            "Alan N. Other");
        PersonRecord record = identities.record(FIRST);
        identities.claimRecord(eileen, record);
        identities.answerRecordClaim(helen, record, true);
        scratch.run("delete from job");
        Sameness same = standing(FIRST, 0);
        assertEquals("claim", same.getGround());
        assertEquals("Alan N. Other", same.getOneName());
        assertEquals("Eileen Power", same.getOtherName());
        assert(same.getOtherHandle() == null);
        // Not the claimant, nor whoever does not edit the paper.
        assert(!identities.mayPart(eileen, same.getStatementNo()));
        assert(!identities.mayPart(miles, same.getStatementNo()));
        assert(identities.mayPart(helen, same.getStatementNo()));
        identities.part(helen, same.getStatementNo());
        assertEquals("Alan N. Other", identities.person(FIRST).getName());
        assert(identities.isUnclaimed(identities.record(FIRST)));
        // She is told; she has no page to be sent to.
        assertEquals(1, letters().size());
        assertEquals("records-parted", letter(0).get("message"));
        assertEquals("Eileen.Power@example.ac.uk", letter(0).get("to"));
        assertEquals("Eileen Power", letter(0).get("name"));
        assertEquals("Alan N. Other", letter(0).get("first"));
        assertEquals("Eileen Power", letter(0).get("second"));
        assert(letter(0).get("person") == null);
    }

    /** 5.1 to 5.5, 3.4, 3.8, 7.2, 7.3 */
    public void testTheHolderOfTwoAccountsJoinsThem() throws Exception {
        Account second = JournalsTest.open(scratch, accounts, "E. E. Power",
                                           "eep@example.org");
        published(hers, eileen);
        identities.identify(helen, now(hers), "1", Identities.SUBMITTER,
                            null, null);
        scratch.run("delete from job");
        PersonRecord record = identities.record(FIRST);
        assertEquals("This record is yours already.",
                     identities.recordClaimObjection(eileen, record));
        assert(identities.recordClaimObjection(second, record) == null);
        assertNotNull(identities.claimRecord(second, record));
        // The holder of the record is told, and no editor.
        assertEquals(1, letters().size());
        assertEquals("record-claimed", letter(0).get("message"));
        assertEquals("Eileen.Power@example.ac.uk", letter(0).get("to"));
        assertEquals("Eileen Power", letter(0).get("name"));
        assertEquals("E. E. Power", letter(0).get("claimant"));
        assertEquals("Eileen Power", letter(0).get("record"));
        assertEquals(FIRST, letter(0).get("person"));
        assertEquals("yes", letter(0).get("yours"));
        // Only the holder answers, signed in with that account.
        assert(!identities.mayAnswerRecordClaim(helen, record));
        assert(!identities.mayAnswerRecordClaim(second, record));
        assert(identities.mayAnswerRecordClaim(eileen, record));
        assert(identities.answerRecordClaim(helen, record, true) == null);
        scratch.run("delete from job");
        RecordClaim answered = identities.answerRecordClaim(eileen, record,
                                                            true);
        assertEquals("confirmed", answered.getOutcome());
        Sameness same = standing(FIRST, 0);
        assertEquals("holder", same.getGround());
        // The account whose record has the handle heads; the other
        // name is beneath.
        PersonRecord one = identities.person(FIRST);
        assertEquals(eileen.getPersonNo(), one.getPersonNo());
        assertEquals("Eileen Power", one.getName());
        assertEquals(1, one.getOtherNames().size());
        assertEquals("E. E. Power", one.getOtherNames().get(0));
        // Signed in with either, she is the author of her paper.
        assert(identities.mayNotObject(second, now(hers), "1") == null);
        assert(identities.mayNotObject(eileen, now(hers), "1") == null);
        assertEquals(1, letters().size());
        assertEquals("record-claim-answered", letter(0).get("message"));
        assertEquals("eep@example.org", letter(0).get("to"));
        assertEquals("confirmed", letter(0).get("outcome"));
        // The letter says who answered: no editor did.
        assertEquals("holder", letter(0).get("by"));
        // Either holder takes it back, and no editor.
        assert(!identities.mayPart(helen, same.getStatementNo()));
        assert(identities.mayPart(eileen, same.getStatementNo()));
        assert(identities.mayPart(second, same.getStatementNo()));
        scratch.run("delete from job");
        assertNotNull(identities.part(second, same.getStatementNo()));
        assertEquals(0, identities.person(FIRST).getOtherNames().size());
        assertEquals("You are not identified with this author.",
                     identities.mayNotObject(second, now(hers), "1"));
        // The other holder is told, not the one who did it.
        assertEquals(1, letters().size());
        assertEquals("records-parted", letter(0).get("message"));
        assertEquals("Eileen.Power@example.ac.uk", letter(0).get("to"));
        assertEquals("Eileen Power", letter(0).get("first"));
        assertEquals("E. E. Power", letter(0).get("second"));
        assertEquals(FIRST, letter(0).get("person"));
    }

    /** 6.1, 6.2, 6.3, 3.4, 3.7 */
    public void testThePressJoinsAndPartsFromTheShell() throws Exception {
        twoRecords();
        identities.identify(helen, now(his), "1", Identities.SUBMITTER,
                            null, null);
        scratch.run("delete from job");
        try {
            identities.join("1999.2/0042", FIRST);
            fail("joined to nothing");
        } catch (IllegalArgumentException e) {
            assertEquals("no person has the handle 1999.2/0042",
                         e.getMessage());
        }
        // What no editor may: a record with an account, Miles
        // McCarthy's, and one without, the second author of hers.
        identities.join(THIRD, SECOND);
        assertEquals("press|null", scratch.found(
                "select ground, made_by from op_sameness"));
        PersonRecord one = identities.person(THIRD);
        assertEquals("Miles McCarthy", one.getName());
        assertEquals(SECOND, one.getHandle());
        assertEquals(THIRD, one.getOtherHandles().get(0));
        assertEquals("A. N. Other", one.getOtherNames().get(0));
        assert(standing(SECOND, 0).getMadeByName() == null);
        // Whoever has an account is told.
        assertEquals(1, letters().size());
        assertEquals("records-joined", letter(0).get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter(0).get("to"));
        assertEquals("Miles McCarthy", letter(0).get("name"));
        assertEquals("Miles McCarthy", letter(0).get("first"));
        assertEquals("A. N. Other", letter(0).get("second"));
        assertEquals(SECOND, letter(0).get("person"));
        try {
            identities.join(SECOND, THIRD);
            fail("joined twice");
        } catch (IllegalArgumentException e) {
            assertEquals(SECOND + " and " + THIRD
                         + " are one person already", e.getMessage());
        }
        try {
            identities.join(FIRST, THIRD);
            fail("two authors of one article joined");
        } catch (IllegalArgumentException e) {
            assertEquals(FIRST + " and " + THIRD
                         + " are both authors of one article",
                         e.getMessage());
        }
        assertEquals(1, rows("op_sameness"));
        // No editor takes back what the press stated; the press
        // does, naming the two in either order.
        assert(!identities.mayPart(helen,
                                   standing(SECOND, 0).getStatementNo()));
        scratch.run("delete from job");
        identities.part(SECOND, THIRD);
        assertEquals("null", scratch.found(
                "select made_by from op_difference"));
        assertEquals("A. N. Other", identities.person(SECOND).getName());
        assertEquals(THIRD, identities.person(THIRD).getHandle());
        assertEquals(1, letters().size());
        assertEquals("records-parted", letter(0).get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter(0).get("to"));
        assertEquals(THIRD, letter(0).get("person"));
        try {
            identities.part(SECOND, THIRD);
            fail("parted twice");
        } catch (IllegalArgumentException e) {
            assertEquals("no statement that stands says that " + SECOND
                         + " and " + THIRD + " are one person",
                         e.getMessage());
        }
    }

    /** 3.1, 7.1 */
    public void testNothingOfItIsEverChanged() throws Exception {
        twoRecords();
        identities.join(helen, identities.record(FIRST), SECOND);
        identities.part(helen, standing(FIRST, 0).getStatementNo());
        assertNeverChanged("op_sameness");
        assertNeverChanged("op_difference");
    }
}
