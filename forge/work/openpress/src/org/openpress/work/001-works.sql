-- Change 1 of Open Press: the tables of works and revisions (note
-- WORK-1).  Table names begin op_ because the database has one
-- space of names.  In PostgreSQL 6.5 a column cannot be removed
-- once made: add with care.
--
-- This file is applied to a database once and is never edited
-- afterwards; what it should have said goes in a later change (note
-- SQL-6 of iterator-sql).

-- name: refusal
-- Nothing is ever put in this table.  A rule on a table that must
-- not be changed turns the change into an insert here, which the
-- constraint rejects by name.  (A rule cannot raise an error of its
-- own, and one that does nothing leaves a Java program waiting for
-- an answer that never comes.)
create table op_refusal (
    attempt     text,
    constraint nothing_stored_is_ever_changed check (attempt is null)
);

-- name: work_number
create sequence op_work_number;

-- name: work
create table op_work (
    work_no     int4 not null,
    handle      text not null,
    state       text not null
);

-- name: work_key
create unique index op_work_key on op_work (work_no);

-- name: work_handle
create unique index op_work_handle on op_work (handle);

-- name: revision
create table op_revision (
    work_no     int4 not null,
    revision_no int4 not null,
    stored_at   datetime not null,
    title       text not null,
    abstract    text
);

-- name: revision_key
create unique index op_revision_key on op_revision (work_no, revision_no);

-- name: revision_no_update
create rule op_revision_no_update as on update to op_revision
    do instead insert into op_refusal values ('update of op_revision');

-- name: revision_no_delete
create rule op_revision_no_delete as on delete to op_revision
    do instead insert into op_refusal values ('delete from op_revision');

-- name: byline
create table op_byline (
    work_no     int4 not null,
    revision_no int4 not null,
    place       int4 not null,
    name        text not null,
    affiliation text
);

-- name: byline_key
create unique index op_byline_key
    on op_byline (work_no, revision_no, place);

-- name: byline_no_update
create rule op_byline_no_update as on update to op_byline
    do instead insert into op_refusal values ('update of op_byline');

-- name: byline_no_delete
create rule op_byline_no_delete as on delete to op_byline
    do instead insert into op_refusal values ('delete from op_byline');

-- name: file
create table op_file (
    work_no     int4 not null,
    revision_no int4 not null,
    name        text not null,
    path        text not null,
    length      int4 not null,
    sha1        text not null
);

-- name: file_key
create unique index op_file_key on op_file (work_no, revision_no, name);

-- name: file_no_update
create rule op_file_no_update as on update to op_file
    do instead insert into op_refusal values ('update of op_file');

-- name: file_no_delete
create rule op_file_no_delete as on delete to op_file
    do instead insert into op_refusal values ('delete from op_file');

-- name: work_event
create table op_work_event (
    sequence    serial,
    work_no     int4 not null,
    event       text not null,
    state       text not null,
    happened_at datetime not null
);

-- name: work_event_no_update
create rule op_work_event_no_update as on update to op_work_event
    do instead insert into op_refusal values ('update of op_work_event');

-- name: work_event_no_delete
create rule op_work_event_no_delete as on delete to op_work_event
    do instead insert into op_refusal values ('delete from op_work_event');
