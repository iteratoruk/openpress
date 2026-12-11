-- Change 22 of Open Press: the claim of a person that a record made
-- without them is themselves, and the statement that two records are
-- one person (note IDENT-2, 6).  Applied to a database once and never
-- edited afterwards (note SQL-6 of iterator-sql).

-- name: record_claim_number
create sequence op_record_claim_number;

-- name: record_claim
-- That a person said the record record_no is themselves.
create table op_record_claim (
    claim_no  int4 not null,
    record_no int4 not null,
    person_no int4 not null,
    made_at   datetime not null
);

-- name: record_claim_key
create unique index op_record_claim_key on op_record_claim (claim_no);

-- name: record_claim_record
create index op_record_claim_record on op_record_claim (record_no);

-- name: record_claim_no_update
create rule op_record_claim_no_update as on update to op_record_claim
    do instead insert into op_refusal values ('update of op_record_claim');

-- name: record_claim_no_delete
create rule op_record_claim_no_delete as on delete to op_record_claim
    do instead insert into op_refusal values ('delete from op_record_claim');

-- name: record_claim_outcome
create table op_record_claim_outcome (
    claim_no    int4 not null,
    outcome     text not null
                check (outcome = 'confirmed' or outcome = 'declined'),
    answered_by int4 not null,
    answered_at datetime not null
);

-- name: record_claim_outcome_key
create unique index op_record_claim_outcome_key
    on op_record_claim_outcome (claim_no);

-- name: record_claim_outcome_no_update
create rule op_record_claim_outcome_no_update as
    on update to op_record_claim_outcome
    do instead insert into op_refusal
               values ('update of op_record_claim_outcome');

-- name: record_claim_outcome_no_delete
create rule op_record_claim_outcome_no_delete as
    on delete to op_record_claim_outcome
    do instead insert into op_refusal
               values ('delete from op_record_claim_outcome');

-- name: same_person
-- That the record record_no and the person person_no are one human
-- being, as an editor stated in confirming a claim.  A record is the
-- same as one person at most.
create table op_same_person (
    record_no int4 not null,
    person_no int4 not null,
    claim_no  int4 not null,
    made_by   int4 not null,
    made_at   datetime not null
);

-- name: same_person_record
create unique index op_same_person_record on op_same_person (record_no);

-- name: same_person_person
create index op_same_person_person on op_same_person (person_no);

-- name: same_person_no_update
create rule op_same_person_no_update as on update to op_same_person
    do instead insert into op_refusal values ('update of op_same_person');

-- name: same_person_no_delete
create rule op_same_person_no_delete as on delete to op_same_person
    do instead insert into op_refusal values ('delete from op_same_person');
