-- Change 15 of Open Press: papers withdrawn before publication (note
-- WITHDRAW-1).  Applied to a database once and never edited
-- afterwards (note SQL-6 of iterator-sql).

-- name: withdrawal
-- What a withdrawal has beside its assertion, whose text is what the
-- author wrote to the editors: the work, and whether it took effect
-- as it was signed (withdrawn) or was put to the editors (asked).
create table op_withdrawal (
    assertion_no int4 not null,
    work_no      int4 not null,
    effect       text not null,
    constraint withdrawn_or_asked check (
        effect = 'withdrawn' or effect = 'asked')
);

-- name: withdrawal_key
create unique index op_withdrawal_key on op_withdrawal (assertion_no);

-- name: withdrawal_work
-- One a work.
create unique index op_withdrawal_work on op_withdrawal (work_no);

-- name: withdrawal_no_update
create rule op_withdrawal_no_update as on update to op_withdrawal
    do instead insert into op_refusal values ('update of op_withdrawal');

-- name: withdrawal_no_delete
create rule op_withdrawal_no_delete as on delete to op_withdrawal
    do instead insert into op_refusal values ('delete from op_withdrawal');

-- name: release
-- A paper let go by an editor at its author's asking: the withdrawal
-- that asked, the work, who released it and when.
create table op_release (
    assertion_no int4 not null,
    work_no      int4 not null,
    released_by  int4 not null,
    released_at  datetime not null
);

-- name: release_work
-- One a work.
create unique index op_release_work on op_release (work_no);

-- name: release_no_update
create rule op_release_no_update as on update to op_release
    do instead insert into op_refusal values ('update of op_release');

-- name: release_no_delete
create rule op_release_no_delete as on delete to op_release
    do instead insert into op_refusal values ('delete from op_release');
