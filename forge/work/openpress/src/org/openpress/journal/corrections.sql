-- The statements of corrections (note CORRECT-1).  Corrections also
-- uses those of the decisions, the journals and the issues.

-- name: correction.insert
insert into op_correction (assertion_no, work_no)
values (:assertionNo, :workNo);

-- name: correction.ofWork
-- The corrections of a work in the order in which they were signed,
-- without their text and without what became of them.
select c.assertion_no, c.work_no, a.revision_no, a.person_no,
       a.signed_as, a.asserted_at
  from op_correction c, op_assertion a
 where c.work_no = :workNo
   and a.assertion_no = c.assertion_no
 order by c.assertion_no;

-- name: correction.outcomes
-- What became of the corrections of a work that have been answered,
-- with the name of the editor who answered each.
select o.assertion_no, o.outcome, o.number, o.reason, o.answered_by,
       p.name as answered_as, o.answered_at
  from op_correction_outcome o, op_person p
 where o.work_no = :workNo
   and p.person_no = o.answered_by
 order by o.assertion_no;

-- name: correction.answer
insert into op_correction_outcome (assertion_no, work_no, outcome, number,
                                   reason, answered_by, answered_at)
values (:assertionNo, :workNo, :outcome, :number, :reason, :answeredBy,
        'now'::datetime);

-- name: correction.published
-- How many corrections of a work have been published, which is the
-- number of the last of them.
select count(*) as number
  from op_correction_outcome
 where work_no = :workNo
   and outcome = 'published';
