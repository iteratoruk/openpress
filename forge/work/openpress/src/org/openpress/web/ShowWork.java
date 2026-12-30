/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 Open Press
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Response;
import com.iterator.web.Request;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.citation.Citation;
import org.openpress.citation.Citations;
import org.openpress.citation.Reference;
import org.openpress.identity.Attribution;
import org.openpress.identity.Identities;
import org.openpress.journal.Article;
import org.openpress.journal.Correction;
import org.openpress.journal.Corrections;
import org.openpress.journal.Decision;
import org.openpress.journal.Decisions;
import org.openpress.journal.Reply;
import org.openpress.journal.Retraction;
import org.openpress.journal.Retractions;
import org.openpress.journal.Reviews;
import org.openpress.journal.Revisions;
import org.openpress.journal.Publications;
import org.openpress.journal.Rounds;
import org.openpress.journal.Submissions;
import org.openpress.journal.Withdrawals;
import org.openpress.journal.Withholding;
import org.openpress.journal.Withholdings;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.BylineEntry;
import org.openpress.work.Revision;
import org.openpress.work.Work;
import org.openpress.work.WorkEvent;
import org.openpress.work.Works;

/**
 * The page of a work, at /works/PREFIX/NUMBER (note doc/pages.txt).
 * The route gives the two halves of the handle as the parameters
 * "prefix" and "number".
 */
public class ShowWork implements Action {

    private Works works;
    private Submissions submissions;
    private Reviews reviews;
    private Decisions decisions;
    private Revisions revisions;
    private Rounds rounds;
    private Publications publications;
    private Corrections corrections;
    private Withdrawals withdrawals;
    private Retractions retractions;
    private Withholdings withholdings;
    private Citations citations;
    private Identities identities;
    private Accounts accounts;
    private Typesettings typesettings;
    private Templates templates;

    public ShowWork(Works works, Submissions submissions, Reviews reviews,
                    Decisions decisions, Revisions revisions,
                    Rounds rounds, Publications publications,
                    Corrections corrections, Withdrawals withdrawals,
                    Retractions retractions, Withholdings withholdings,
                    Citations citations, Identities identities,
                    Accounts accounts, Typesettings typesettings,
                    Templates templates) {
        this.withholdings = withholdings;
        this.citations = citations;
        this.identities = identities;
        this.retractions = retractions;
        this.corrections = corrections;
        this.withdrawals = withdrawals;
        this.publications = publications;
        this.rounds = rounds;
        this.revisions = revisions;
        this.works = works;
        this.submissions = submissions;
        this.reviews = reviews;
        this.decisions = decisions;
        this.accounts = accounts;
        this.typesettings = typesettings;
        this.templates = templates;
    }

    /**
     * The handle, if it is that of a published article here other
     * than this one; otherwise null (CITE-3, 5.4).
     */
    private String held(Work citing, String handle) {
        Work cited = handle == null ? null : works.find(handle);
        if (cited == null || cited.getWorkNo() == citing.getWorkNo()
                || publications.ofWork(cited.getWorkNo()) == null) {
            return null;
        }
        return cited.getHandle();
    }

    public Response answer(Request request) {
        Work work = works.find(request.getParameter("prefix") + "/"
                               + request.getParameter("number"));
        // Until it is published, a work is the business of its
        // submitter, its editors and its reviewers; to anybody else it
        // is not there (SUBMIT-1, 6.1; REVIEW-1, 6.1).  Once it is
        // published the article is anybody's, and the record beneath
        // it is theirs still (PUBLISH-1, 5.1, 5.4).
        Account reader = SignedIn.account(request, accounts);
        Article article = work == null ? null
                : publications.ofWork(work.getWorkNo());
        boolean privy = work != null && submissions.maySee(reader, work);
        if (work == null || (article == null && !privy)) {
            return Response.notFound();
        }
        List latestFirst = new ArrayList(work.getRevisions());
        Collections.reverse(latestFirst);
        Map values = new HashMap();
        values.put("work", work);
        Revision current = (Revision) latestFirst.get(0);
        values.put("current", current);
        // The byline, each name with the handle of the person it is
        // identified with, if it is (IDENT-1, 5.1).
        List attributions = article == null ? new ArrayList()
                : identities.attributions(work);
        List byline = new ArrayList();
        boolean unidentified = false;
        for (int i = 0; i < current.getByline().size(); i++) {
            BylineEntry written = (BylineEntry) current.getByline().get(i);
            Map author = new HashMap();
            author.put("it", written);
            author.put("handle", null);
            author.put("after", after(i, current.getByline().size()));
            for (int j = 0; j < attributions.size(); j++) {
                Attribution attribution = (Attribution) attributions.get(j);
                if (attribution.getPlace() != written.getPlace()) {
                    continue;
                }
                // Not while the person objects (IDENT-2, 5.2).
                author.put("handle", attribution.isShown()
                        ? attribution.getHandle() : null);
                unidentified = unidentified
                        || attribution.getPersonNo() == null;
            }
            byline.add(author);
        }
        values.put("byline", byline);
        // An article with a name that leads to no person asks its
        // readers whether it is theirs (IDENT-2, 4.5).
        values.put("unidentified",
                   new Boolean(article != null && unidentified));
        values.put("article", article);
        values.put("days", article == null ? null : days(work, article));
        // The corrections published beside the article, in full, for
        // anybody, and the day of the last (CORRECT-1, 5.2, 5.3).
        List beside = new ArrayList();
        String corrected = null;
        if (article != null) {
            List published = corrections.published(work.getWorkNo());
            for (int i = 0; i < published.size(); i++) {
                Correction correction = (Correction) published.get(i);
                corrected = ShowCorrection.day(correction.getAnsweredAt());
                Map entry = new HashMap();
                entry.put("it", correction);
                entry.put("html",
                          WriteReview.rendered(correction.getWords(), 4));
                entry.put("day", corrected);
                beside.add(entry);
            }
        }
        values.put("beside", beside);
        // The retraction of the article, in full, for anybody
        // (RETRACT-1, 4.2).
        Retraction retraction = article == null ? null
                : retractions.ofWork(work.getWorkNo());
        values.put("retraction", retraction);
        values.put("retractionHtml", retraction == null ? null
                : WriteReview.rendered(retraction.getWords(), 3));
        values.put("retractedOn", retraction == null ? null
                : ShowCorrection.day(retraction.getAssertedAt()));
        // What the press says in the place of the text, if it
        // withholds it (WITHHOLD-1, 4.2).
        Withholding withholding = article == null ? null
                : withholdings.ofWork(work.getWorkNo());
        values.put("withholding", withholding);
        // The references of the article, which are part of its text
        // (CITE-2, 6.1, 6.3).
        List references = new ArrayList();
        if (article != null && withholding == null) {
            List kept = typesettings.references(article.getTypesettingNo());
            for (int i = 0; i < kept.size(); i++) {
                Reference reference = (Reference) kept.get(i);
                Map entry = new HashMap();
                entry.put("it", reference);
                entry.put("held", held(work, reference.getHandle()));
                references.add(entry);
            }
        }
        values.put("references", references);
        // The published articles here that cite it (CITE-3, 5.1).
        List citing = new ArrayList();
        if (article != null) {
            List citedBy = citations.citedBy(work.getWorkNo());
            for (int i = 0; i < citedBy.size(); i++) {
                citing.add(publications.ofWork(
                        ((Citation) citedBy.get(i)).getCitingWorkNo()));
            }
        }
        values.put("citing", citing);
        values.put("statementHtml", withholding == null ? null
                : WriteReview.rendered(withholding.getStatement(), 3));
        values.put("withheldOn", withholding == null ? null
                : ShowCorrection.day(withholding.getWithheldAt()));
        values.put("corrected", corrected);
        values.put("privy", new Boolean(privy));
        if (privy) {
            record(values, reader, work, latestFirst);
        }
        return Response.html(templates.render("work/show.html", values));
    }

    /**
     * The days on which a published work was received, accepted and
     * published, as an article gives them (PUBLISH-1, 5.2).
     */
    private static Map days(Work work, Article article) {
        SimpleDateFormat day = new SimpleDateFormat("d MMMM yyyy",
                                                    Locale.UK);
        day.setTimeZone(TimeZone.getTimeZone("GMT"));
        Map days = new HashMap();
        days.put("received", "");
        days.put("accepted", "");
        List history = work.getHistory();
        for (int i = 0; i < history.size(); i++) {
            WorkEvent event = (WorkEvent) history.get(i);
            if (WorkEvent.SUBMITTED.equals(event.getEvent())) {
                days.put("received", day.format(event.getHappenedAt()));
            } else if (WorkEvent.ACCEPTED.equals(event.getEvent())) {
                days.put("accepted", day.format(event.getHappenedAt()));
            }
        }
        days.put("published", day.format(article.getPublishedAt()));
        return days;
    }

    /** What the page gives those who may see the record of the work. */
    private void record(Map values, Account reader, Work work,
                        List latestFirst) {
        Revision current = (Revision) latestFirst.get(0);
        // The proof of the latest revision, or why there is none
        // (TYPESET-1, 6.3).
        values.put("typesetting", typesettings.latest(work.getWorkNo(),
                current.getRevisionNo()));
        // Each revision with its proof, if it could be typeset
        // (ROUND-1, 6.1).
        List listed = new ArrayList();
        for (int i = 0; i < latestFirst.size(); i++) {
            Revision revision = (Revision) latestFirst.get(i);
            Typesetting latest = typesettings.latest(work.getWorkNo(),
                    revision.getRevisionNo());
            Map entry = new HashMap();
            entry.put("revision", revision);
            entry.put("proof", latest != null
                    && Typesetting.TYPESET.equals(latest.getOutcome())
                    ? latest : null);
            listed.add(entry);
        }
        values.put("revisions", listed);
        // The way to the earlier rounds, for whoever has one to read
        // (ROUND-1, 5.4).
        values.put("hasRounds",
                   new Boolean(!rounds.read(reader, work).isEmpty()));
        values.put("submission", submissions.ofWork(work.getWorkNo()));
        // The way to its reviewers, for its editors alone (REVIEW-1,
        // 3.2).
        values.put("mayAsk", new Boolean(reviews.mayAsk(reader, work)));
        // The way to decide, for its editors while it is open, and to
        // its decisions, for them and its submitter (DECISION-1, 3.2,
        // 7.4).
        values.put("mayDecide", new Boolean(reviews.mayAsk(reader, work)
                                            && decisions.isOpen(work)));
        // The decisions and the author's replies in the order in which
        // they were signed, for the same readers (REVISE-1, 7.4).
        List record = new ArrayList();
        if (decisions.mayRead(reader, work)) {
            List made = decisions.ofWork(work.getWorkNo());
            List replies = revisions.ofWork(work.getWorkNo());
            int d = 0;
            int r = 0;
            while (d < made.size() || r < replies.size()) {
                boolean decision = r == replies.size()
                        || (d < made.size()
                            && ((Decision) made.get(d)).getAssertionNo()
                               < ((Reply) replies.get(r)).getAssertionNo());
                Map entry = new HashMap();
                entry.put("kind", decision ? "decision" : "reply");
                entry.put("it", decision ? made.get(d++) : replies.get(r++));
                record.add(entry);
            }
        }
        values.put("record", record);
        // The way to send it again, for its submitter while a revised
        // paper would be taken (REVISE-1, 4.1).
        String occasion = revisions.occasion(reader, work);
        values.put("occasion", occasion == null ? "" : occasion);
        // The way to its passing for press, for those who may read
        // it (PRESS-1, 6.3).
        values.put("passed", new Boolean(
                (Work.PASSED.equals(work.getState())
                 || Work.PUBLISHED.equals(work.getState()))
                && decisions.mayRead(reader, work)));
        // The way to publish it, for its editors once it is passed
        // (PUBLISH-1, 4.1).
        values.put("mayPublish",
                   new Boolean(publications.mayPublish(reader, work)));
        // The withdrawal of the paper, for its author and editors;
        // the way to withdraw it or to ask, for its author; and the
        // way to release it, for its editors (WITHDRAW-1, 4.1, 5.1).
        values.put("withdrawal", withdrawals.read(reader, work));
        String withdrawing = withdrawals.occasion(reader, work);
        values.put("withdrawing", withdrawing == null ? "" : withdrawing);
        values.put("mayRelease",
                   new Boolean(withdrawals.mayRelease(reader, work)));
        // Every correction with its standing, and the way to make
        // one, for the author and the editors of the work alone
        // (CORRECT-1, 5.7).
        values.put("corrections", corrections.ofWork(reader, work));
        values.put("mayCorrect", corrections.mayPublish(reader, work)
                ? "editor"
                : corrections.mayPropose(reader, work) ? "author" : "");
        // The way to retract the article, for the editors of the
        // work (RETRACT-1, 3.1).
        values.put("mayRetract",
                   new Boolean(retractions.mayRetract(reader, work)));
        // The way to say who the authors are, for the editors of
        // the work (IDENT-1, 5.2).
        values.put("mayIdentify",
                   new Boolean(identities.mayIdentify(reader, work)));
        // The way to tell them, for its submitter (IDENT-2, 3.6).
        values.put("mayPropose",
                   new Boolean(identities.mayPropose(reader, work)));
        // The way to write a review, for whoever one is awaited of,
        // and to the review they returned (REVIEW-2, 3.3).
        values.put("awaited",
                   new Boolean(reviews.awaited(reader, work) != null));
        values.put("returned", reviews.returnedBy(reader, work));
    }

    /**
     * What follows the name at a place, counted from 0, of a byline
     * of so many names: a comma, "and" before the last, nothing after
     * it (PAGE-1, 2.6).
     */
    static String after(int place, int names) {
        if (place == names - 1) {
            return "";
        }
        if (place == names - 2) {
            return " and";
        }
        return ",";
    }
}
