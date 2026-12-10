-- The statements of retraction (note RETRACT-1).  Retractions also
-- uses those of the decisions, the journals and the issues.

-- name: retraction.insert
insert into op_retraction (assertion_no, work_no)
values (:assertionNo, :workNo);

-- name: retraction.ofWork
-- The retraction of a work, without its text.
select x.assertion_no, x.work_no, a.revision_no, a.person_no,
       a.signed_as, a.asserted_at
  from op_retraction x, op_assertion a
 where x.work_no = :workNo
   and a.assertion_no = x.assertion_no;
