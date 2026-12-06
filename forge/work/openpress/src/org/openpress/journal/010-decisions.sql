-- Change 10 of Open Press: the editors' decisions (note DECISION-1).
-- Applied to a database once and never edited afterwards (note SQL-6
-- of iterator-sql).

-- name: decision
-- What a decision has beside its assertion, whose text is the
-- editor's words to the author.  The work and revision are the
-- assertion's own, kept here too for the index below.
-- last_request_no is the number of the last request for a review
-- that there was, of any work, when the decision was made: it closes
-- the requests of its work up to that number.  (Not by their times:
-- 'now' is the second in which a transaction began, and a request
-- may follow a decision within the second.)
create table op_decision (
    assertion_no    int4 not null,
    work_no         int4 not null,
    revision_no     int4 not null,
    last_request_no int4 not null,
    decision        text not null
                    constraint a_decision_is_one_of_three
                    check (decision = 'accept' or decision = 'revise'
                           or decision = 'reject')
);

-- name: decision_key
create unique index op_decision_key on op_decision (assertion_no);

-- name: decision_once
-- One decision to a revision.
create unique index op_decision_once on op_decision (work_no, revision_no);

-- name: decision_no_update
create rule op_decision_no_update as on update to op_decision
    do instead insert into op_refusal values ('update of op_decision');

-- name: decision_no_delete
create rule op_decision_no_delete as on delete to op_decision
    do instead insert into op_refusal values ('delete from op_decision');
