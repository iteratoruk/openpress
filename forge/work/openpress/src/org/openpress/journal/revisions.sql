-- The statements of revised papers and their replies (note REVISE-1).
-- Revisions also uses those of the decisions (decisions.sql).

-- name: reply.insert
insert into op_reply (assertion_no, decision_no)
values (:assertionNo, :decisionNo);

-- name: reply.ofWork
-- The replies of a work, the earliest first, without their words.
select r.assertion_no, r.decision_no, a.work_no, a.revision_no,
       a.person_no, a.signed_as, a.asserted_at
  from op_reply r, op_assertion a
 where a.work_no = :workNo
   and a.assertion_no = r.assertion_no
 order by r.assertion_no;
