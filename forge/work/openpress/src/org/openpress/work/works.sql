-- The statements of works and revisions (note WORK-1).

-- name: work.nextNumber
select nextval('op_work_number') as work_no;

-- name: work.insert
insert into op_work (work_no, handle, state)
values (:workNo, :handle, :state);

-- name: work.byHandle
select work_no, handle, state from op_work where handle = :handle;

-- name: work.lock
-- Whoever asks second waits here until the first has finished.
select work_no, handle, state from op_work where handle = :handle
   for update;

-- name: work.setState
update op_work set state = :state where work_no = :workNo;

-- name: work.disagreements
-- The works whose state is not the one their history ends in, and
-- those with no history.  It should find nothing.
select w.handle
  from op_work w, op_work_event e
 where e.work_no = w.work_no
   and e.sequence = (select max(l.sequence) from op_work_event l
                      where l.work_no = w.work_no)
   and e.state <> w.state
union
select w.handle
  from op_work w
 where not exists (select 1 from op_work_event e
                    where e.work_no = w.work_no)
 order by 1;

-- name: revision.next
select coalesce(max(revision_no), 0) + 1 as revision_no
  from op_revision where work_no = :workNo;

-- name: revision.insert
insert into op_revision (work_no, revision_no, stored_at, title, abstract)
values (:workNo, :revisionNo, 'now'::datetime, :title, :abstract);

-- name: revision.ofWork
select work_no, revision_no, stored_at, title, abstract
  from op_revision where work_no = :workNo
 order by revision_no;

-- name: byline.insert
insert into op_byline (work_no, revision_no, place, name, affiliation)
values (:workNo, :revisionNo, :place, :name, :affiliation);

-- name: byline.ofWork
select work_no, revision_no, place, name, affiliation
  from op_byline where work_no = :workNo
 order by revision_no, place;

-- name: file.insert
insert into op_file (work_no, revision_no, name, path, length, sha1)
values (:workNo, :revisionNo, :name, :path, :length, :sha1);

-- name: file.ofWork
select work_no, revision_no, name, path, length, sha1
  from op_file where work_no = :workNo
 order by revision_no, name;

-- name: event.insert
insert into op_work_event (work_no, event, state, happened_at, person_no)
values (:workNo, :event, :state, 'now'::datetime, :personNo);

-- name: event.ofWork
select sequence, work_no, event, state, happened_at, person_no
  from op_work_event where work_no = :workNo
 order by sequence;
