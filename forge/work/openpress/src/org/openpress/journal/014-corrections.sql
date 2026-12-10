-- Change 14 of Open Press: corrections of articles (note CORRECT-1).
-- Applied to a database once and never edited afterwards (note SQL-6
-- of iterator-sql).

-- name: correction
-- What a correction has beside its assertion, whose text is the
-- correction itself: the work whose article it corrects.
create table op_correction (
    assertion_no int4 not null,
    work_no      int4 not null
);

-- name: correction_key
create unique index op_correction_key on op_correction (assertion_no);

-- name: correction_work
create index op_correction_work on op_correction (work_no);

-- name: correction_no_update
create rule op_correction_no_update as on update to op_correction
    do instead insert into op_refusal values ('update of op_correction');

-- name: correction_no_delete
create rule op_correction_no_delete as on delete to op_correction
    do instead insert into op_refusal values ('delete from op_correction');

-- name: correction_outcome
-- What became of a correction: published beside its article, with
-- the next number among those of the article, or declined, with the
-- words of the editor to its author.  The rule is written as three
-- small constraints because PostgreSQL 6.5 keeps each constraint in
-- one row of its catalogue, and one that says it all is too big for
-- a row.
create table op_correction_outcome (
    assertion_no int4 not null,
    work_no      int4 not null,
    outcome      text not null,
    number       int4,
    reason       text,
    answered_by  int4 not null,
    answered_at  datetime not null,
    constraint published_has_a_number check (
        (outcome = 'published' and number is not null)
        or (outcome = 'declined' and number is null)),
    constraint declined_has_a_reason check (
        (outcome = 'declined' and reason is not null)
        or (outcome = 'published' and reason is null)),
    constraint numbered_from_one check (number is null or number > 0)
);

-- name: correction_outcome_key
-- A correction is answered once.
create unique index op_correction_outcome_key
    on op_correction_outcome (assertion_no);

-- name: correction_number
-- No number is used twice of one article.  (An index holds any
-- number of rows that have no number.)
create unique index op_correction_number
    on op_correction_outcome (work_no, number);

-- name: correction_outcome_no_update
create rule op_corr_outcome_no_update as on update to op_correction_outcome
    do instead insert into op_refusal
    values ('update of op_correction_outcome');

-- name: correction_outcome_no_delete
create rule op_corr_outcome_no_delete as on delete to op_correction_outcome
    do instead insert into op_refusal
    values ('delete from op_correction_outcome');
