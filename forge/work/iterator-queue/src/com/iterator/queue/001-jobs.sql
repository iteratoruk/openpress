-- Change 1 of the series "queue": the work table of iterator-queue
-- (note QUEUE-1).  Jobs of every queue are kept here.  A row of
-- PostgreSQL 6.5 holds about 8000 characters, of which the body may
-- have 4000.  Applied to a database once and never edited afterwards
-- (note SQL-6 of iterator-sql).

-- name: table
create table job (
    sequence     serial,
    queue        text not null,
    correlation  text,
    content_type text,
    body         text,
    state        text not null,
    attempts     int4 not null,
    not_before   datetime,
    trouble      text,
    finished_at  datetime
);
