-- The statements of the editors' decisions (note DECISION-1).

-- name: decision.insert
insert into op_decision (assertion_no, work_no, revision_no,
                         last_request_no, decision)
values (:assertionNo, :workNo, :revisionNo, :lastRequestNo, :decision);

-- name: decision.lastRequest
-- The number of the last request for a review there is, of any work;
-- null when nobody has ever been asked.
-- ad: requests are closed by number and not by time, on purpose.
-- now in 6.5 is whole seconds, and two things do happen in one second.
select max(request_no) as last_request_no from op_review_request;

-- name: decision.ofWork
-- The decisions of a work, the earliest first, without their words.
select d.assertion_no, d.decision, d.last_request_no, a.work_no,
       a.revision_no, a.person_no, a.signed_as, a.asserted_at
  from op_decision d, op_assertion a
 where d.work_no = :workNo
   and a.assertion_no = d.assertion_no
 order by d.assertion_no;

-- name: decision.latestRevision
-- The number of the latest revision of a work.
select max(revision_no) as revision_no
  from op_revision
 where work_no = :workNo;

-- name: decision.author
-- Where to write to the person who submitted a work.
select a.address
  from op_submission s, op_account a
 where s.work_no = :workNo
   and a.person_no = s.person_no;

-- name: decision.state
-- The state of a work as it now is.
select work_no, state from op_work where work_no = :workNo;

-- name: decision.ofLatest
-- How many decisions the latest revision of a work has: none or one.
select count(*) as decided
  from op_decision d
 where d.work_no = :workNo
   and d.revision_no = (select max(x.revision_no) from op_revision x
                         where x.work_no = :workNo);
