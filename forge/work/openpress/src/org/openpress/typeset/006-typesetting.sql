-- Change 6 of Open Press: the record of typesettings (note TYPESET-1).
-- Applied to a database once and never edited afterwards (note SQL-6
-- of iterator-sql).

-- name: typesetting_number
create sequence op_typesetting_number;

-- name: typesetting
-- One attempt to make a PDF of one revision of a work.  The proof and
-- the log are in the file store under typeset/NUMBER.
create table op_typesetting (
    typesetting_no int4 not null,
    work_no        int4 not null,
    revision_no    int4 not null,
    outcome        text not null
                   check (outcome = 'typeset' or outcome = 'failed'),
    reason         text,
    proof          text,
    pages          int4,
    typeset_at     datetime not null
);

-- name: typesetting_key
create unique index op_typesetting_key on op_typesetting (typesetting_no);

-- name: typesetting_revision
create index op_typesetting_revision
    on op_typesetting (work_no, revision_no);

-- name: typesetting_no_update
create rule op_typesetting_no_update as on update to op_typesetting
    do instead insert into op_refusal values ('update of op_typesetting');

-- name: typesetting_no_delete
create rule op_typesetting_no_delete as on delete to op_typesetting
    do instead insert into op_refusal values ('delete from op_typesetting');
