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
package org.openpress.web;

import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Works;

/**
 * The proof and the log of a typesetting, sent as files (note
 * doc/typesetting.txt, TYPESET-1, 6.4).
 */
public class ShowTypesetTest extends TestCase {

    private Scratch scratch;
    private FileStore store;
    private Typesettings typesettings;
    private Account author;
    private Account stranger;
    private ShowTypeset action;

    public ShowTypesetTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            store = new FileStore(scratch.root());
            Works works = new Works(scratch.database(), store, "1999.1");
            Accounts accounts = new Accounts(scratch.database(), 259200);
            Submissions submissions = new Submissions(scratch.database(),
                                                      works);
            typesettings = new Typesettings(scratch.database(), works);
            action = new ShowTypeset(works, submissions,
                    new org.openpress.journal.Publications(scratch.database()),
                    new org.openpress.journal.Withholdings(scratch.database()),
                    accounts, typesettings, store);
            new Journals(scratch.database()).found("stubbs",
                                                   "The Stubbs Review");
            author = JournalsTest.open(scratch, accounts, "Eileen Power",
                                       "Eileen.Power@example.ac.uk");
            stranger = JournalsTest.open(scratch, accounts, "A. Stranger",
                                         "Stranger@example.invalid");
            for (int i = 1; i <= 2; i++) {
                Manuscript manuscript = new Manuscript();
                manuscript.setTitle("Medieval People " + i);
                manuscript.addAuthor("Eileen Power", null);
                manuscript.addFile("medieval.tex", scratch.written(
                        "medieval.tex", "\\documentclass{article}\n"));
                submissions.submit(author, "stubbs", manuscript);
            }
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

    /** A typesetting of work 1, its proof and log in the store. */
    private Typesetting typeset() {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(1);
        typesetting.setRevisionNo(1);
        typesetting.setOutcome(Typesetting.TYPESET);
        typesetting.setProof("medieval.pdf");
        typesetting.setPages(new Integer(1));
        String at = "typeset/" + typesetting.getTypesettingNo() + "/";
        store.store(at + "medieval.pdf",
                    scratch.written("medieval.pdf", "%PDF-1.2"));
        store.store(at + "typeset.log",
                    scratch.written("typeset.log", "This is pdfTeX"));
        typesettings.record(typesetting);
        return typesetting;
    }

    private Response asked(Account by, String number, String typesetting,
                           String name) {
        Map named = new HashMap();
        named.put("prefix", "1999.1");
        named.put("number", number);
        named.put("typesetting", typesetting);
        named.put("name", name);
        Request browser = new Request("r", "GET", "/works/1999.1/" + number
                + "/typeset/" + typesetting + "/" + name, named);
        if (by != null) {
            SignedIn.signIn(browser.beginSession(), by);
        }
        return action.answer(browser);
    }

    private void assertNotFound(Response response) {
        assertEquals(404, response.getStatus());
        assertEquals(Response.notFound().getText(), response.getText());
    }

    /** 6.4, WEB-4 */
    public void testTheProofIsSentAsAFile() {
        Typesetting typesetting = typeset();
        String n = String.valueOf(typesetting.getTypesettingNo());
        Response response = asked(author, "0001", n, "medieval.pdf");
        assertEquals(200, response.getStatus());
        assertEquals("application/pdf", response.getContentType());
        assertEquals(store.file("typeset/" + n + "/medieval.pdf"),
                     response.getFile());
    }

    /** 6.4 */
    public void testTheLogIsSentAsText() {
        String n = String.valueOf(typeset().getTypesettingNo());
        Response response = asked(author, "0001", n, "typeset.log");
        assertEquals("text/plain", response.getContentType());
        assertEquals(store.file("typeset/" + n + "/typeset.log"),
                     response.getFile());
    }

    /** 6.4; SUBMIT-1, 6.1 */
    public void testNobodyElseHasThem() {
        String n = String.valueOf(typeset().getTypesettingNo());
        assertNotFound(asked(null, "0001", n, "medieval.pdf"));
        assertNotFound(asked(stranger, "0001", n, "medieval.pdf"));
        assertNotFound(asked(stranger, "0001", n, "typeset.log"));
    }

    /** 6.4: only the files of that typesetting of that work. */
    public void testNothingElseIsSent() {
        String n = String.valueOf(typeset().getTypesettingNo());
        assertNotFound(asked(author, "0002", n, "medieval.pdf"));
        assertNotFound(asked(author, "0001", n, "medieval.tex"));
        assertNotFound(asked(author, "0001", n, "../../works/0001/1/medieval.tex"));
        assertNotFound(asked(author, "0001", "99", "medieval.pdf"));
        assertNotFound(asked(author, "0001", "one", "medieval.pdf"));
        assertNotFound(asked(author, "0003", n, "medieval.pdf"));
    }
}
