-- Change 23 of Open Press: the statements that two records are one
-- person and that they are not (note IDENT-3).  Applied to a database
-- once and never edited afterwards (note SQL-6 of iterator-sql).

-- name: sameness_number
create sequence op_sameness_number;

-- name: sameness
-- That the records one_no and other_no are one person.  The ground
-- says how it came to be stated; made_by is null for the press.
create table op_sameness (
    statement_no int4 not null,
    one_no       int4 not null,
    other_no     int4 not null,
    ground       text not null
                 check (ground = 'claim' or ground = 'holder'
                        or ground = 'editor' or ground = 'press'),
    claim_no     int4,
    made_by      int4,
    made_at      datetime not null
);

-- name: sameness_key
create unique index op_sameness_key on op_sameness (statement_no);

-- name: sameness_one
create index op_sameness_one on op_sameness (one_no);

-- name: sameness_other
create index op_sameness_other on op_sameness (other_no);

-- name: sameness_no_update
create rule op_sameness_no_update as on update to op_sameness
    do instead insert into op_refusal values ('update of op_sameness');

-- name: sameness_no_delete
create rule op_sameness_no_delete as on delete to op_sameness
    do instead insert into op_refusal values ('delete from op_sameness');

-- name: difference
-- That the two records of a statement of sameness are two people
-- after all: the statement stands no longer.
create table op_difference (
    statement_no int4 not null,
    made_by      int4,
    made_at      datetime not null
);

-- name: difference_key
create unique index op_difference_key on op_difference (statement_no);

-- name: difference_no_update
create rule op_difference_no_update as on update to op_difference
    do instead insert into op_refusal values ('update of op_difference');

-- name: difference_no_delete
create rule op_difference_no_delete as on delete to op_difference
    do instead insert into op_refusal values ('delete from op_difference');

-- name: same_person_carried
-- What change 22 kept: each a confirmed claim of a record.
insert into op_sameness (statement_no, one_no, other_no, ground, claim_no,
                         made_by, made_at)
select nextval('op_sameness_number'), record_no, person_no, 'claim',
       claim_no, made_by, made_at
  from op_same_person;

-- name: same_person_removed
drop table op_same_person;
