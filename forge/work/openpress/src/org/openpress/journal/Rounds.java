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

import java.util.ArrayList;
import java.util.List;

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;

import org.openpress.account.Account;
import org.openpress.assertion.Assertions;
import org.openpress.work.Work;

/**
 * The rounds of a work that have been decided, as they are shown to
 * the reviewers of a later round (note ROUND-1, whose sections these
 * are).  It has no statements of its own: it reads with those of the
 * reviews, the decisions and the revised papers.
 * (com.iterator.sql.Work, a transaction's piece of work, is written
 * in full here: Work is the paper.)
 */
public class Rounds {

    private Database database;

    public Rounds(Database database) {
        this.database = database;
    }

    /**
     * The record of each round of the work that the holder of the
     * account may read, the first round first: for a reviewer, the
     * rounds decided before the latest request by which they see the
     * work; for one of the editors of the work, every round that has
     * been decided (5.3).
     *
     * @param reader null for nobody signed in
     * @return Rounds; empty if there is none for them
     */
    public List read(final Account reader, final Work work) {
        if (reader == null) {
            return new ArrayList();
        }
        return (List) database.transact(new com.iterator.sql.Work() {
            public Object run(DatabaseSession session) {
                List rounds = new ArrayList();
                // A round is read if its decision closed the requests
                // up to a number below this.
                int below;
                if (Reviews.mayAsk(session, reader, work)) {
                    below = Integer.MAX_VALUE;
                } else {
                    ReviewRequest asked = new ReviewRequest();
                    asked.setWorkNo(work.getWorkNo());
                    asked.setPersonNo(new Integer(reader.getPersonNo()));
                    List sighted = session.query("request.sighted", asked,
                                                 ReviewRequest.class);
                    if (sighted.isEmpty()) {
                        return rounds;
                    }
                    below = ((ReviewRequest) sighted.get(0)).getRequestNo();
                }
                Decision of = new Decision();
                of.setWorkNo(work.getWorkNo());
                List decisions = session.query("decision.ofWork", of,
                                               Decision.class);
                Reply answering = new Reply();
                answering.setWorkNo(work.getWorkNo());
                List replies = session.query("reply.ofWork", answering,
                                             Reply.class);
                for (int i = 0; i < decisions.size(); i++) {
                    Decision decision = (Decision) decisions.get(i);
                    if (decision.getLastRequestNo().intValue() >= below) {
                        break;
                    }
                    Round round = new Round();
                    round.setNumber(i + 1);
                    round.setRevisionNo(decision.getRevisionNo());
                    // The reports as the author was shown them, and
                    // nothing else of the decision (5.1).
                    round.setReports(Decisions.numbered(session,
                            work.getWorkNo(), decision.getAssertionNo())
                            .getReports());
                    for (int j = 0; j < replies.size(); j++) {
                        Reply reply = (Reply) replies.get(j);
                        if (reply.getDecisionNo()
                                == decision.getAssertionNo()) {
                            round.setReply(Assertions.text(session,
                                    reply.getAssertionNo()));
                            round.setRepliedAt(reply.getAssertedAt());
                            round.setRevisedAs(reply.getRevisionNo());
                        }
                    }
                    rounds.add(round);
                }
                return rounds;
            }
        });
    }
}
