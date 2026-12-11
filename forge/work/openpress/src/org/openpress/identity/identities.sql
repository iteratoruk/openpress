-- The statements of identity (note IDENT-1).  Identities also uses
-- those of the accounts, the works, the journals, the decisions and
-- the issues.

-- name: attribution.ofArticle
-- The byline of the revision of a work that was published.
select b.work_no, b.revision_no, b.place, b.name, b.affiliation
  from op_article a, op_byline b
 where a.work_no = :workNo
   and b.work_no = a.work_no
   and b.revision_no = a.revision_no
 order by b.place;

-- name: identification.nextNumber
select nextval('op_identification_number') as identification_no;

-- name: identification.insert
insert into op_identification (identification_no, work_no, revision_no,
                               place, person_no, made_by, made_at)
values (:identificationNo, :workNo, :revisionNo, :place, :personNo,
        :madeBy, 'now'::datetime);

-- name: identification.standing
-- The latest identification of each place of a work.
select i.identification_no, i.work_no, i.revision_no, i.place,
       i.person_no, i.made_by, i.made_at
  from op_identification i
 where i.work_no = :workNo
   and i.identification_no =
       (select max(j.identification_no) from op_identification j
         where j.work_no = i.work_no and j.place = i.place)
 order by i.place;

-- name: identification.articles
-- The published works with a place that is now identified with a
-- person, the latest published first.
select distinct a.work_no, a.published_at
  from op_identification i, op_article a
 where i.person_no = :personNo
   and a.work_no = i.work_no
   and i.identification_no =
       (select max(j.identification_no) from op_identification j
         where j.work_no = i.work_no and j.place = i.place)
 order by a.published_at desc, a.work_no desc;

-- name: personRecord.byNumber
select p.person_no, p.name, h.handle, h.given_at
  from op_person p, op_person_handle h
 where p.person_no = :personNo
   and h.person_no = p.person_no;

-- name: personRecord.byHandle
select p.person_no, p.name, h.handle, h.given_at
  from op_person p, op_person_handle h
 where h.handle = :handle
   and p.person_no = h.person_no;

-- name: personHandle.nextNumber
select nextval('op_person_handle_number') as number;

-- name: personHandle.insert
insert into op_person_handle (person_no, handle, given_at)
values (:personNo, :handle, 'now'::datetime);

-- name: identification.account
-- The account of a person, if they have one that is in use.
select account_no, person_no, address, address_key, password, state
  from op_account
 where person_no = :personNo
   and state = 'active';
