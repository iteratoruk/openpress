-- Change 12 of Open Press: papers passed for press (note PRESS-1).
-- Applied to a database once and never edited afterwards (note SQL-6
-- of iterator-sql).

-- name: passing
-- What a passing has beside its assertion, whose text is the terms
-- of publication as they were signed: the work, and the typesetting
-- that made the proof it passes.
create table op_passing (
    assertion_no   int4 not null,
    work_no        int4 not null,
    typesetting_no int4 not null
);

-- name: passing_key
create unique index op_passing_key on op_passing (assertion_no);

-- name: passing_once
-- A work is passed once.
create unique index op_passing_once on op_passing (work_no);

-- name: passing_no_update
create rule op_passing_no_update as on update to op_passing
    do instead insert into op_refusal values ('update of op_passing');

-- name: passing_no_delete
create rule op_passing_no_delete as on delete to op_passing
    do instead insert into op_refusal values ('delete from op_passing');
