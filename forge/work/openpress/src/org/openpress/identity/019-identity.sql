-- Change 19 of Open Press: the handles of persons and the
-- identification of the authors of published articles (note
-- IDENT-1).  Applied to a database once and never edited afterwards
-- (note SQL-6 of iterator-sql).

-- name: person_handle_number
create sequence op_person_handle_number;

-- name: person_handle
-- The handle of a person, given when the person is first identified
-- with a name in a byline, and never changed or given to another.
create table op_person_handle (
    person_no int4 not null,
    handle    text not null,
    given_at  datetime not null
);

-- name: person_handle_person
create unique index op_person_handle_person on op_person_handle (person_no);

-- name: person_handle_handle
create unique index op_person_handle_handle on op_person_handle (handle);

-- name: person_handle_no_update
create rule op_person_handle_no_update as on update to op_person_handle
    do instead insert into op_refusal values ('update of op_person_handle');

-- name: person_handle_no_delete
create rule op_person_handle_no_delete as on delete to op_person_handle
    do instead insert into op_refusal values ('delete from op_person_handle');

-- name: identification_number
create sequence op_identification_number;

-- name: identification
-- That the name at a place in the byline of the published revision
-- of a work is a person, as an editor said at a time.  person_no is
-- empty when the editor said it is nobody.  The latest of a place
-- is the one that stands.
create table op_identification (
    identification_no int4 not null,
    work_no           int4 not null,
    revision_no       int4 not null,
    place             int4 not null,
    person_no         int4,
    made_by           int4 not null,
    made_at           datetime not null
);

-- name: identification_key
create unique index op_identification_key
    on op_identification (identification_no);

-- name: identification_place
create index op_identification_place on op_identification (work_no, place);

-- name: identification_person
create index op_identification_person on op_identification (person_no);

-- name: identification_no_update
create rule op_identification_no_update as on update to op_identification
    do instead insert into op_refusal values ('update of op_identification');

-- name: identification_no_delete
create rule op_identification_no_delete as on delete to op_identification
    do instead insert into op_refusal values ('delete from op_identification');
