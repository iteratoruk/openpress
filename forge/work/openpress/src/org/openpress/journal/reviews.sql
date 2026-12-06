-- The statements of asking for reviews (note REVIEW-1).  Times are
-- the database's own.

-- name: request.insert
insert into op_review_request (request_no, work_no, asked_by, name,
                               address, address_key, token_digest,
                               asked_at, expires_at)
values (nextval('op_review_request_number'), :workNo, :askedBy, :name,
        :address, :addressKey, :tokenDigest, 'now'::datetime,
        'now'::datetime + :lifetime::timespan);

-- name: request.byDigest
-- A request whatever its standing, with the handle of its work and the
-- editor who asked, as a person and as an account.
select r.request_no, r.work_no, w.handle, r.asked_by,
       p.name as asker_name, a.address as asker_address,
       r.name, r.address, r.asked_at, r.expires_at,
       (r.expires_at <= 'now'::datetime) as lapsed,
       r.answer, r.answered_at, r.person_no, r.answered_as
  from op_review_request r, op_work w, op_person p, op_account a
 where r.token_digest = :tokenDigest
   and w.work_no = r.work_no
   and p.person_no = r.asked_by
   and a.person_no = r.asked_by;

-- name: request.ofWork
-- The earliest first.
select r.request_no, r.work_no, w.handle, r.asked_by,
       p.name as asker_name, r.name, r.address, r.asked_at, r.expires_at,
       (r.expires_at <= 'now'::datetime) as lapsed,
       r.answer, r.answered_at, r.person_no, r.answered_as
  from op_review_request r, op_work w, op_person p
 where r.work_no = :workNo
   and w.work_no = r.work_no
   and p.person_no = r.asked_by
 order by r.request_no;

-- name: request.standing
-- How many requests of the work to the address have been agreed to,
-- or wait for an answer within their time (3.5).
select count(*) as asked
  from op_review_request
 where work_no = :workNo
   and address_key = :addressKey
   and (answer = 'agreed'
        or (answer is null and expires_at > 'now'::datetime));

-- name: request.answer
-- Only one that is unanswered and within its time, so that whoever
-- is second changes nothing.
update op_review_request
   set answer = :answer, answered_at = 'now'::datetime,
       person_no = :personNo, answered_as = :answeredAs
 where request_no = :requestNo
   and answer is null
   and expires_at > 'now'::datetime;

-- name: request.reviewer
-- Whether the person is a reviewer of the work: how many requests of
-- it they have agreed to.
select count(*) as asked
  from op_review_request
 where work_no = :workNo
   and person_no = :personNo
   and answer = 'agreed';

-- name: request.ofReviewer
-- What a person has agreed to review, the latest agreed first, with
-- the title of the latest revision of each work.
select r.request_no, r.work_no, w.handle, v.title,
       j.title as journal_title, r.answer, r.answered_at
  from op_review_request r, op_work w, op_revision v, op_submission s,
       op_journal j
 where r.person_no = :personNo
   and r.answer = 'agreed'
   and w.work_no = r.work_no
   and v.work_no = r.work_no
   and v.revision_no = (select max(x.revision_no) from op_revision x
                         where x.work_no = r.work_no)
   and s.work_no = r.work_no
   and j.journal_no = s.journal_no
 order by r.answered_at desc, r.request_no desc;
