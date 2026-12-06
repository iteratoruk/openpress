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
package org.openpress.journal;

import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.commons.literal.ObjectLiteral;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.account.Registration;
import org.openpress.work.Scratch;

/**
 * Journals and their editors, against the scratch database.  The
 * section numbers are those of the note doc/submission.txt
 * (SUBMIT-1).
 */
public class JournalsTest extends TestCase {

    private Scratch scratch;
    private Accounts accounts;
    private Journals journals;

    public JournalsTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            accounts = new Accounts(scratch.database(), 259200);
            journals = new Journals(scratch.database());
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            scratch.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    /** Registers and confirms: the account is open afterwards. */
    public static Account open(Scratch scratch, Accounts accounts,
                               String name,
                               String address) throws Exception {
        Registration asked = new Registration();
        asked.setName(name);
        asked.setAddress(address);
        asked.setPassword("a password of some length");
        accounts.register(asked);
        Map letter = ObjectLiteral.read(scratch.found("select body from job"
                + " where sequence = (select max(sequence) from job)"));
        return accounts.confirm((String) letter.get("token"));
    }

    private void assertRefused(String code, String title, String saying) {
        try {
            journals.found(code, title);
            fail("founded " + code);
        } catch (IllegalArgumentException e) {
            assert(e.getMessage(), e.getMessage().indexOf(saying) >= 0);
        }
    }

    /** 3.1 */
    public void testFounding() throws Exception {
        journals.found("stubbs", "The Stubbs Review");
        Journal journal = journals.named("stubbs");
        assertEquals("stubbs", journal.getCode());
        assertEquals("The Stubbs Review", journal.getTitle());
        assert("no time of founding", journal.getFoundedAt() != null);
        assertEquals(null, journals.named("bodleian"));
    }

    /** 3.1 */
    public void testTheJournalsInOrderOfTitle() throws Exception {
        journals.found("stubbs", "The Stubbs Review");
        journals.found("logic", "Oxford Logic Papers");
        List all = journals.all();
        assertEquals(2, all.size());
        assertEquals("logic", ((Journal) all.get(0)).getCode());
        assertEquals("stubbs", ((Journal) all.get(1)).getCode());
    }

    /** 3.1 */
    public void testACodeIsSmallLettersDigitsAndHyphens() throws Exception {
        assertRefused("Stubbs", "The Stubbs Review", "code");
        assertRefused("1999", "The Stubbs Review", "code");
        assertRefused("stubbs review", "The Stubbs Review", "code");
        assertRefused("", "The Stubbs Review", "code");
        assertRefused("abcdefghijklmnopqrstu", "The Stubbs Review", "code");
        journals.found("st-1999", "The Stubbs Review");
    }

    /** 3.1 */
    public void testATitleIsRequiredAndNotTooLong() throws Exception {
        assertRefused("stubbs", "  ", "title");
        assertRefused("stubbs", null, "title");
        StringBuffer long_ = new StringBuffer();
        for (int i = 0; i < 201; i++) {
            long_.append('x');
        }
        assertRefused("stubbs", long_.toString(), "title");
    }

    /** 3.1 */
    public void testNoTwoJournalsHaveOneCode() throws Exception {
        journals.found("stubbs", "The Stubbs Review");
        assertRefused("stubbs", "Another", "stubbs");
    }

    /** 3.2 */
    public void testAppointingAnEditorByAddress() throws Exception {
        journals.found("stubbs", "The Stubbs Review");
        journals.found("logic", "Oxford Logic Papers");
        Account miles = open(scratch, accounts, "Miles McCarthy",
                             "Miles.McCarthy@example.ac.uk");
        journals.appoint("stubbs", "miles.mccarthy@EXAMPLE.ac.uk");
        Journal stubbs = journals.named("stubbs");
        Journal logic = journals.named("logic");
        assert(journals.isEditor(miles.getPersonNo(), stubbs.getJournalNo()));
        assert(!journals.isEditor(miles.getPersonNo(), logic.getJournalNo()));
        List editors = journals.editors(stubbs.getJournalNo());
        assertEquals(1, editors.size());
        Editor editor = (Editor) editors.get(0);
        assertEquals(miles.getPersonNo(), editor.getPersonNo());
        assertEquals("Miles McCarthy", editor.getName());
        assertEquals("Miles.McCarthy@example.ac.uk", editor.getAddress());
        assertEquals(0, journals.editors(logic.getJournalNo()).size());
    }

    /** 3.2 */
    public void testAppointingTwiceChangesNothing() throws Exception {
        journals.found("stubbs", "The Stubbs Review");
        open(scratch, accounts, "Miles McCarthy",
             "Miles.McCarthy@example.ac.uk");
        journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
        journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
        assertEquals(1, journals.editors(
                journals.named("stubbs").getJournalNo()).size());
    }

    /** 3.2 */
    public void testAnEditorMustHaveAnAccount() throws Exception {
        journals.found("stubbs", "The Stubbs Review");
        try {
            journals.appoint("stubbs", "Nobody@example.ac.uk");
            fail("appointed nobody");
        } catch (IllegalArgumentException e) {
            assert(e.getMessage(),
                   e.getMessage().indexOf("Nobody@example.ac.uk") >= 0);
        }
        open(scratch, accounts, "Miles McCarthy",
             "Miles.McCarthy@example.ac.uk");
        try {
            journals.appoint("bodleian", "Miles.McCarthy@example.ac.uk");
            fail("appointed to no journal");
        } catch (IllegalArgumentException e) {
            assert(e.getMessage(), e.getMessage().indexOf("bodleian") >= 0);
        }
    }

    /** EDITOR-1, 4 */
    public void testTheJournalsAPersonEditsInOrderOfTitle() throws Exception {
        journals.found("stubbs", "The Stubbs Review");
        journals.found("logic", "Oxford Logic Papers");
        journals.found("bodleian", "The Bodleian Record");
        Account miles = open(scratch, accounts, "Miles McCarthy",
                             "Miles.McCarthy@example.ac.uk");
        Account eileen = open(scratch, accounts, "Eileen Power",
                              "Eileen.Power@example.ac.uk");
        journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
        journals.appoint("logic", "Miles.McCarthy@example.ac.uk");
        journals.appoint("bodleian", "Eileen.Power@example.ac.uk");
        List his = journals.editedBy(miles.getPersonNo());
        assertEquals(2, his.size());
        assertEquals("logic", ((Journal) his.get(0)).getCode());
        assertEquals("Oxford Logic Papers", ((Journal) his.get(0)).getTitle());
        assertEquals("stubbs", ((Journal) his.get(1)).getCode());
        Account stranger = open(scratch, accounts, "A. Stranger",
                                "Stranger@example.invalid");
        assertEquals(0, journals.editedBy(stranger.getPersonNo()).size());
    }
}
