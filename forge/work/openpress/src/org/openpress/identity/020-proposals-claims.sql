-- Change 20 of Open Press: what the submitter of a paper proposes of
-- its authors, and what a person claims of a name in a byline (note
-- IDENT-2, 3 and 4).  Applied to a database once and never edited
-- afterwards (note SQL-6 of iterator-sql).

-- name: proposal_number
create sequence op_proposal_number;

-- name: proposal
-- What the submitter of a work said of the name at a place in the
-- byline of a revision.  who is the choice; person_no is there for
-- submitter and handle, name for new.  The latest of a place of a
-- revision is the one that stands.
create table op_proposal (
    proposal_no int4 not null,
    work_no     int4 not null,
    revision_no int4 not null,
    place       int4 not null,
    who         text not null
                check (who = 'submitter' or who = 'handle'
                       or who = 'new' or who = 'nobody'),
    person_no   int4,
    name        text,
    made_by     int4 not null,
    made_at     datetime not null
);

-- name: proposal_key
create unique index op_proposal_key on op_proposal (proposal_no);

-- name: proposal_place
create index op_proposal_place on op_proposal (work_no, revision_no, place);

-- name: proposal_no_update
create rule op_proposal_no_update as on update to op_proposal
    do instead insert into op_refusal values ('update of op_proposal');

-- name: proposal_no_delete
create rule op_proposal_no_delete as on delete to op_proposal
    do instead insert into op_refusal values ('delete from op_proposal');

-- name: claim_number
create sequence op_claim_number;

-- name: claim
-- That a person said the name at a place in the byline of a
-- published work is theirs.
create table op_claim (
    claim_no    int4 not null,
    work_no     int4 not null,
    revision_no int4 not null,
    place       int4 not null,
    person_no   int4 not null,
    made_at     datetime not null
);

-- name: claim_key
create unique index op_claim_key on op_claim (claim_no);

-- name: claim_place
create index op_claim_place on op_claim (work_no, place);

-- name: claim_no_update
create rule op_claim_no_update as on update to op_claim
    do instead insert into op_refusal values ('update of op_claim');

-- name: claim_no_delete
create rule op_claim_no_delete as on delete to op_claim
    do instead insert into op_refusal values ('delete from op_claim');

-- name: claim_outcome
-- How an editor answered a claim; a claim without one is waiting.
create table op_claim_outcome (
    claim_no    int4 not null,
    outcome     text not null
                check (outcome = 'confirmed' or outcome = 'declined'),
    answered_by int4 not null,
    answered_at datetime not null
);

-- name: claim_outcome_key
create unique index op_claim_outcome_key on op_claim_outcome (claim_no);

-- name: claim_outcome_no_update
create rule op_claim_outcome_no_update as on update to op_claim_outcome
    do instead insert into op_refusal values ('update of op_claim_outcome');

-- name: claim_outcome_no_delete
create rule op_claim_outcome_no_delete as on delete to op_claim_outcome
    do instead insert into op_refusal values ('delete from op_claim_outcome');
