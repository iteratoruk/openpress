-- Change 5 of Open Press: journals, their editors, and what is
-- submitted to them; and who did each thing to a work (note SUBMIT-1).
-- Applied to a database once and never edited afterwards (note SQL-6
-- of iterator-sql).

-- name: journal_number
create sequence op_journal_number;

-- name: journal
create table op_journal (
    journal_no  int4 not null,
    code        text not null,
    title       text not null,
    founded_at  datetime not null
);

-- name: journal_key
create unique index op_journal_key on op_journal (journal_no);

-- name: journal_code
create unique index op_journal_code on op_journal (code);

-- name: journal_editor
create table op_journal_editor (
    journal_no   int4 not null,
    person_no    int4 not null,
    appointed_at datetime not null
);

-- name: journal_editor_key
create unique index op_journal_editor_key
    on op_journal_editor (journal_no, person_no);

-- name: submission
-- A work sent to a journal by a person.  A work is submitted once.
create table op_submission (
    work_no      int4 not null,
    journal_no   int4 not null,
    person_no    int4 not null,
    submitted_at datetime not null
);

-- name: submission_key
create unique index op_submission_key on op_submission (work_no);

-- name: submission_person
create index op_submission_person on op_submission (person_no);

-- name: submission_no_update
create rule op_submission_no_update as on update to op_submission
    do instead insert into op_refusal values ('update of op_submission');

-- name: submission_no_delete
create rule op_submission_no_delete as on delete to op_submission
    do instead insert into op_refusal values ('delete from op_submission');

-- name: work_event_person
-- Who made it happen, where somebody did (WORK-1, 8.1).  Null for
-- what was stored before.
alter table op_work_event add column person_no int4;
