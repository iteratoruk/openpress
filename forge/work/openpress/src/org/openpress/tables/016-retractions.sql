-- Change 16 of Open Press: articles retracted by their editors (note
-- RETRACT-1).  Applied to a database once and never edited
-- afterwards (note SQL-6 of iterator-sql).

-- name: retraction
-- What a retraction has beside its assertion, whose text is the
-- notice: the work whose article is retracted.
create table op_retraction (
    assertion_no int4 not null,
    work_no      int4 not null
);

-- name: retraction_key
create unique index op_retraction_key on op_retraction (assertion_no);

-- name: retraction_work
-- One a work.
create unique index op_retraction_work on op_retraction (work_no);

-- name: retraction_no_update
create rule op_retraction_no_update as on update to op_retraction
    do instead insert into op_refusal values ('update of op_retraction');

-- name: retraction_no_delete
create rule op_retraction_no_delete as on delete to op_retraction
    do instead insert into op_refusal values ('delete from op_retraction');
