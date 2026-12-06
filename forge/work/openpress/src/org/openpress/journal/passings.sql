-- The statements of passing for press (note PRESS-1).  Passings also
-- uses those of the decisions (decisions.sql).

-- name: passing.insert
insert into op_passing (assertion_no, work_no, typesetting_no)
values (:assertionNo, :workNo, :typesettingNo);

-- name: passing.ofWork
-- The passing of a work, without its text.
select p.assertion_no, p.work_no, p.typesetting_no, a.revision_no,
       a.person_no, a.signed_as, a.asserted_at, t.proof, t.pages
  from op_passing p, op_assertion a, op_typesetting t
 where p.work_no = :workNo
   and a.assertion_no = p.assertion_no
   and t.typesetting_no = p.typesetting_no;
