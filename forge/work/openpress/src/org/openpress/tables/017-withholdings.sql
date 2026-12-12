-- Change 17 of Open Press: the text of an article withheld by the
-- press (note WITHHOLD-1).  Applied to a database once and never
-- edited afterwards (note SQL-6 of iterator-sql).

-- name: withholding
-- The work whose text is no longer sent, what the press says in its
-- place, and when.  A statement is at most 2,000 characters, so
-- that it fits a row.
create table op_withholding (
    work_no     int4 not null,
    statement   text not null,
    withheld_at datetime not null
);

-- name: withholding_work
-- One a work.
create unique index op_withholding_work on op_withholding (work_no);

-- name: withholding_no_update
create rule op_withholding_no_update as on update to op_withholding
    do instead insert into op_refusal values ('update of op_withholding');

-- name: withholding_no_delete
create rule op_withholding_no_delete as on delete to op_withholding
    do instead insert into op_refusal values ('delete from op_withholding');
