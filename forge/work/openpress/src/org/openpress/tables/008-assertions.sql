-- Change 8 of Open Press: assertions (note REVIEW-2).  Applied to a
-- database once and never edited afterwards (note SQL-6 of
-- iterator-sql).

-- name: assertion_number
create sequence op_assertion_number;

-- name: assertion
-- A statement signed by a person about a revision of a work.
-- signed_as is their name as it was when they signed.  The kinds are
-- the program's to know; "review" is the first.
create table op_assertion (
    assertion_no int4 not null,
    kind         text not null,
    work_no      int4 not null,
    revision_no  int4 not null,
    person_no    int4 not null,
    signed_as    text not null,
    asserted_at  datetime not null
);

-- name: assertion_key
create unique index op_assertion_key on op_assertion (assertion_no);

-- name: assertion_work
create index op_assertion_work on op_assertion (work_no);

-- name: assertion_no_update
create rule op_assertion_no_update as on update to op_assertion
    do instead insert into op_refusal values ('update of op_assertion');

-- name: assertion_no_delete
create rule op_assertion_no_delete as on delete to op_assertion
    do instead insert into op_refusal values ('delete from op_assertion');

-- name: assertion_text
-- The text of an assertion, in parts numbered from 1, because no row
-- may be larger than about 8000 bytes.
create table op_assertion_text (
    assertion_no int4 not null,
    part_no      int4 not null,
    body         text not null
);

-- name: assertion_text_key
create unique index op_assertion_text_key
    on op_assertion_text (assertion_no, part_no);

-- name: assertion_text_no_update
create rule op_assertion_text_no_update as on update to op_assertion_text
    do instead insert into op_refusal
    values ('update of op_assertion_text');

-- name: assertion_text_no_delete
create rule op_assertion_text_no_delete as on delete to op_assertion_text
    do instead insert into op_refusal
    values ('delete from op_assertion_text');
