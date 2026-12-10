-- The statements of withdrawal (note WITHDRAW-1).  Withdrawals also
-- uses those of the decisions, the journals and the reviews.

-- name: withdrawal.insert
insert into op_withdrawal (assertion_no, work_no, effect)
values (:assertionNo, :workNo, :effect);

-- name: withdrawal.ofWork
-- The withdrawal of a work, without its text.
select x.assertion_no, x.work_no, x.effect, a.revision_no, a.person_no,
       a.signed_as, a.asserted_at
  from op_withdrawal x, op_assertion a
 where x.work_no = :workNo
   and a.assertion_no = x.assertion_no;

-- name: release.insert
insert into op_release (assertion_no, work_no, released_by, released_at)
values (:assertionNo, :workNo, :releasedBy, 'now'::datetime);

-- name: release.ofWork
-- Who released a work, and when.
select r.released_by, p.name as released_as, r.released_at
  from op_release r, op_person p
 where r.work_no = :workNo
   and p.person_no = r.released_by;
