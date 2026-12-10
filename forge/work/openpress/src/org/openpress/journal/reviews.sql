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
-- or wait for an answer within their time (3.5), leaving out those
-- that a decision has closed (REVISE-1, 6.2).
select count(*) as asked
  from op_review_request r
 where r.work_no = :workNo
   and r.address_key = :addressKey
   and (r.answer = 'agreed'
        or (r.answer is null and r.expires_at > 'now'::datetime))
   and not exists (select 1 from op_decision d
                    where d.work_no = r.work_no
                      and d.last_request_no >= r.request_no);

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
-- it they have agreed to that no decision has closed or that a review
-- of theirs answers (REVISE-1, 8.1).
select count(*) as asked
  from op_review_request r
 where r.work_no = :workNo
   and r.person_no = :personNo
   and r.answer = 'agreed'
   and (exists (select 1 from op_review v
                 where v.request_no = r.request_no)
        or (not exists (select 1 from op_decision d
                         where d.work_no = r.work_no
                           and d.last_request_no >= r.request_no)
            and not exists (select 1 from op_work_event e
                             where e.work_no = r.work_no
                               and e.event = 'withdrawn')));

-- name: request.ofReviewer
-- What a person has agreed to review and still sees (REVISE-1, 8.2),
-- the latest agreed first, with the title of the latest revision of
-- each work.
select r.request_no, r.work_no, w.handle, v.title,
       j.title as journal_title, r.answer, r.answered_at
  from op_review_request r, op_work w, op_revision v, op_submission s,
       op_journal j
 where r.person_no = :personNo
   and r.answer = 'agreed'
   and (exists (select 1 from op_review y
                 where y.request_no = r.request_no)
        or (not exists (select 1 from op_decision d
                         where d.work_no = r.work_no
                           and d.last_request_no >= r.request_no)
            and not exists (select 1 from op_work_event e
                             where e.work_no = r.work_no
                               and e.event = 'withdrawn')))
   and w.work_no = r.work_no
   and v.work_no = r.work_no
   and v.revision_no = (select max(x.revision_no) from op_revision x
                         where x.work_no = r.work_no)
   and s.work_no = r.work_no
   and j.journal_no = s.journal_no
 order by r.answered_at desc, r.request_no desc;

-- name: request.awaited
-- The requests of the work that the person agreed to, that no review
-- answers and that no decision has closed, the earliest first, each
-- with the editor who asked (REVIEW-2, 3.1; DECISION-1, 6.1).
select r.request_no, r.work_no, w.handle, r.asked_by,
       p.name as asker_name, a.address as asker_address,
       r.name, r.address
  from op_review_request r, op_work w, op_person p, op_account a
 where r.work_no = :workNo
   and r.person_no = :personNo
   and r.answer = 'agreed'
   and not exists (select 1 from op_review v
                    where v.request_no = r.request_no)
   and not exists (select 1 from op_decision d
                    where d.work_no = r.work_no
                      and d.last_request_no >= r.request_no)
   and not exists (select 1 from op_work_event e
                    where e.work_no = r.work_no
                      and e.event = 'withdrawn')
   and w.work_no = r.work_no
   and p.person_no = r.asked_by
   and a.person_no = r.asked_by
 order by r.request_no;

-- name: review.insert
insert into op_review (assertion_no, request_no, recommendation, note)
values (:assertionNo, :requestNo, :recommendation, :note);

-- name: review.numbered
-- The review of that number if it is of that work, without its report.
select v.assertion_no, v.request_no, v.recommendation, v.note,
       a.work_no, a.revision_no, a.person_no, a.signed_as, a.asserted_at
  from op_review v, op_assertion a
 where v.assertion_no = :assertionNo
   and a.assertion_no = v.assertion_no
   and a.work_no = :workNo;

-- name: review.ofWork
-- The reviews of a work, the earliest first, without their reports.
select v.assertion_no, v.request_no, v.recommendation, v.note,
       a.work_no, a.revision_no, a.person_no, a.signed_as, a.asserted_at
  from op_review v, op_assertion a
 where a.work_no = :workNo
   and a.assertion_no = v.assertion_no
 order by v.assertion_no;

-- name: review.byPerson
-- What a person has returned of a work, the latest first, without the
-- reports.
select v.assertion_no, v.request_no, v.recommendation, v.note,
       a.work_no, a.revision_no, a.person_no, a.signed_as, a.asserted_at
  from op_review v, op_assertion a
 where a.work_no = :workNo
   and a.person_no = :personNo
   and a.assertion_no = v.assertion_no
 order by v.assertion_no desc;

-- name: request.closed
-- The requests of a work that are closed: every one made before a
-- decision on the work (DECISION-1, 6.1), and every one of a work
-- that has been withdrawn (WITHDRAW-1, 7.2).
select r.request_no
  from op_review_request r
 where r.work_no = :workNo
   and (exists (select 1 from op_decision d
                 where d.work_no = r.work_no
                   and d.last_request_no >= r.request_no)
        or exists (select 1 from op_work_event e
                    where e.work_no = r.work_no
                      and e.event = 'withdrawn'));

-- name: request.reviewed
-- How many requests of the work to the address a review answers
-- (ROUND-1, 4.2).
select count(*) as asked
  from op_review_request r
 where r.work_no = :workNo
   and r.address_key = :addressKey
   and exists (select 1 from op_review v
                where v.request_no = r.request_no);

-- name: request.sighted
-- The requests by which a person sees the work as its reviewer
-- (REVISE-1, 8.1), the latest first.
select r.request_no
  from op_review_request r
 where r.work_no = :workNo
   and r.person_no = :personNo
   and r.answer = 'agreed'
   and (exists (select 1 from op_review v
                 where v.request_no = r.request_no)
        or (not exists (select 1 from op_decision d
                         where d.work_no = r.work_no
                           and d.last_request_no >= r.request_no)
            and not exists (select 1 from op_work_event e
                             where e.work_no = r.work_no
                               and e.event = 'withdrawn')))
 order by r.request_no desc;
