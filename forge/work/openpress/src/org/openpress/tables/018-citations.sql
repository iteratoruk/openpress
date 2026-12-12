-- Change 18 of Open Press: the handles that the references of a
-- typesetting name (note CITE-3).  Applied to a database once and
-- never edited afterwards (note SQL-6 of iterator-sql).

-- name: cited_handle
-- A reference of a typesetting that has the field handle: the
-- typesetting, the place of the reference in its list from 1, and
-- the handle as the author wrote it.  Whether the press holds such
-- a work is not asked here.
create table op_cited_handle (
    typesetting_no int4 not null,
    place          int4 not null,
    handle         text not null
);

-- name: cited_handle_place
create unique index op_cited_handle_place
    on op_cited_handle (typesetting_no, place);

-- name: cited_handle_handle
create index op_cited_handle_handle on op_cited_handle (handle);

-- name: cited_handle_no_update
create rule op_cited_handle_no_update as on update to op_cited_handle
    do instead insert into op_refusal values ('update of op_cited_handle');

-- name: cited_handle_no_delete
create rule op_cited_handle_no_delete as on delete to op_cited_handle
    do instead insert into op_refusal values ('delete from op_cited_handle');
