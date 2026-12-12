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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

import junit.framework.TestCase;

import com.iterator.commons.literal.ObjectLiteral;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.journal.Article;
import org.openpress.journal.Decisions;
import org.openpress.journal.Issues;
import org.openpress.journal.Journal;
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Passings;
import org.openpress.journal.Publications;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * What the tests of identity share: The Stubbs Review and two
 * papers for it (notes IDENT-1 and IDENT-2).
 */
public abstract class IdentityCase extends TestCase {

    protected Scratch scratch;
    protected Accounts accounts;
    protected Journals journals;
    protected Works works;
    protected Submissions submissions;
    protected Decisions decisions;
    protected Typesettings typesettings;
    protected Passings passings;
    protected Issues issues;
    protected Publications publications;
    protected Identities identities;
    protected Journal stubbs;
    protected Account miles;
    protected Account helen;
    protected Account eileen;
    protected Work his;
    protected Work hers;

    public IdentityCase(String name) {
        super(name);
    }

    /**
     * The Stubbs Review, edited by Miles McCarthy and Helen Cam, with
     * a paper of his, 1999.1/0001, and a paper of Eileen Power's,
     * 1999.1/0002; each names A. N. Other as its second author.
     */
    protected void setUp() {
        try {
            scratch = new Scratch();
            accounts = new Accounts(scratch.database(), 259200);
            journals = new Journals(scratch.database());
            works = new Works(scratch.database(),
                              new FileStore(scratch.root()), "1999.1");
            submissions = new Submissions(scratch.database(), works);
            decisions = new Decisions(scratch.database());
            typesettings = new Typesettings(scratch.database(), works);
            passings = new Passings(scratch.database());
            issues = new Issues(scratch.database());
            publications = new Publications(scratch.database());
            identities = new Identities(scratch.database(), "1999.2");
            journals.found("stubbs", "The Stubbs Review");
            stubbs = journals.named("stubbs");
            miles = JournalsTest.open(scratch, accounts, "Miles McCarthy",
                                      "Miles.McCarthy@example.ac.uk");
            helen = JournalsTest.open(scratch, accounts, "Helen Cam",
                                      "Helen.Cam@example.ac.uk");
            eileen = JournalsTest.open(scratch, accounts, "Eileen Power",
                                       "Eileen.Power@example.ac.uk");
            journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
            journals.appoint("stubbs", "Helen.Cam@example.ac.uk");
            his = submissions.submit(miles, "stubbs",
                    paper("The Speculative Public", "M. McCarthy"));
            hers = submissions.submit(eileen, "stubbs",
                    paper("Medieval People", "Eileen Power"));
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

    protected Manuscript paper(String title, String author) {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle(title);
        manuscript.setAbstract("What it says.");
        manuscript.addAuthor(author, null);
        manuscript.addAuthor("A. N. Other", "Oxford");
        manuscript.addFile("paper.tex", scratch.written("paper.tex",
                "\\documentclass{article}\n"));
        return manuscript;
    }

    protected Work now(Work work) {
        return works.find(work.getHandle());
    }

    /** Typeset, and accepted by Helen Cam; the letters forgotten. */
    protected void accepted(Work work) throws Exception {
        typeset(work, 1);
        decisions.decide(helen, now(work), "accept", "Gladly.");
        scratch.run("delete from job");
    }

    /** A proof of a revision. */
    protected void typeset(Work work, int revisionNo) throws Exception {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(work.getWorkNo());
        typesetting.setRevisionNo(revisionNo);
        typesetting.setOutcome(Typesetting.TYPESET);
        typesetting.setProof("paper.pdf");
        typesetting.setPages(new Integer(3));
        typesettings.record(typesetting);
    }

    /** Typeset, accepted, passed and published by Helen Cam. */
    protected void published(Work work, Account author) throws Exception {
        accepted(work);
        press(work, author);
    }

    /** Passed for press by its author and published by Helen Cam. */
    protected void press(Work work, Account author) throws Exception {
        if (issues.current(stubbs.getJournalNo()) == null) {
            issues.open(helen, stubbs, null, "2000");
        }
        passings.pass(author, now(work),
                passings.typesetting(now(work)).getTypesettingNo());
        if (publications.publish(helen, now(work)) == null) {
            throw new IllegalStateException("not published");
        }
        scratch.run("delete from job");
    }

    /** That nothing kept in a table can be changed or deleted. */
    protected void assertNeverChanged(String table) throws Exception {
        String[] attempts = {
            "update " + table + " set made_at = 'now'",
            "delete from " + table
        };
        for (int i = 0; i < attempts.length; i++) {
            try {
                scratch.run(attempts[i]);
            } catch (Exception e) {
                assert(e.toString(), e.toString().indexOf(
                        "nothing_stored_is_ever_changed") >= 0);
                continue;
            }
            fail("done: " + attempts[i]);
        }
    }

    protected Map letter(int n) throws Exception {
        return (Map) letters().get(n);
    }

    protected List letters() throws Exception {
        String bodies = scratch.found("select body from job"
                + " where queue = 'mail' order by sequence");
        List letters = new ArrayList();
        StringTokenizer lines = new StringTokenizer(bodies, "\n");
        while (lines.hasMoreTokens()) {
            letters.add(ObjectLiteral.read(lines.nextToken()));
        }
        return letters;
    }

    protected int rows(String table) throws Exception {
        return Integer.parseInt(scratch.found("select count(*) from "
                                              + table));
    }

    protected Attribution attribution(Work work, int place) {
        return (Attribution) identities.attributions(now(work))
                .get(place - 1);
    }
}
