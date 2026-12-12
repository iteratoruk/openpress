-- Change 21 of Open Press: the objection of a person that an
-- identification of them is wrong, and how an editor answered it
-- (note IDENT-2, 5).  Applied to a database once and never edited
-- afterwards (note SQL-6 of iterator-sql).

-- name: objection_number
create sequence op_objection_number;

-- name: objection
-- That the person an identification names said it is not them.
-- Until it has an outcome the identification is not shown.
create table op_objection (
    objection_no      int4 not null,
    identification_no int4 not null,
    person_no         int4 not null,
    words             text,
    made_at           datetime not null
);

-- name: objection_key
create unique index op_objection_key on op_objection (objection_no);

-- name: objection_identification
create unique index op_objection_identification
    on op_objection (identification_no);

-- name: objection_no_update
create rule op_objection_no_update as on update to op_objection
    do instead insert into op_refusal values ('update of op_objection');

-- name: objection_no_delete
create rule op_objection_no_delete as on delete to op_objection
    do instead insert into op_refusal values ('delete from op_objection');

-- name: objection_outcome
-- How an editor answered an objection: the identification was set
-- aside, or upheld for the reason given.
create table op_objection_outcome (
    objection_no int4 not null,
    outcome      text not null
                 check (outcome = 'set aside' or outcome = 'upheld'),
    reason       text,
    answered_by  int4 not null,
    answered_at  datetime not null
);

-- name: objection_outcome_key
create unique index op_objection_outcome_key
    on op_objection_outcome (objection_no);

-- name: objection_outcome_no_update
create rule op_objection_outcome_no_update as
    on update to op_objection_outcome
    do instead insert into op_refusal
               values ('update of op_objection_outcome');

-- name: objection_outcome_no_delete
create rule op_objection_outcome_no_delete as
    on delete to op_objection_outcome
    do instead insert into op_refusal
               values ('delete from op_objection_outcome');
