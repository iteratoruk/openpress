-- The statements DatabaseMigrator keeps its record with (note SQL-6).

-- name: migrator.recordExists
select count(*) as number from pg_class where relname = 'schema_change';

-- name: migrator.makeRecord
create table schema_change (
    series      text not null,
    number      int4 not null,
    name        text not null,
    applied_at  datetime not null
);

-- name: migrator.lock
lock table schema_change in exclusive mode;

-- name: migrator.applied
select series, number, name, applied_at from schema_change
 where series = :series order by number;

-- name: migrator.record
insert into schema_change (series, number, name, applied_at)
values (:series, :number, :name, 'now');
