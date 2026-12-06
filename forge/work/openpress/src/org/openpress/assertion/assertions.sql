-- The statements of assertions (note REVIEW-2).  Times are the
-- database's own.

-- name: assertion.next
select nextval('op_assertion_number') as assertion_no;

-- name: assertion.insert
insert into op_assertion (assertion_no, kind, work_no, revision_no,
                          person_no, signed_as, asserted_at)
values (:assertionNo, :kind, :workNo, :revisionNo, :personNo, :signedAs,
        'now'::datetime);

-- name: assertion.numbered
select assertion_no, kind, work_no, revision_no, person_no, signed_as,
       asserted_at
  from op_assertion
 where assertion_no = :assertionNo;

-- name: assertionPart.insert
insert into op_assertion_text (assertion_no, part_no, body)
values (:assertionNo, :partNo, :body);

-- name: assertionPart.of
-- In the order in which they make the text.
select assertion_no, part_no, body
  from op_assertion_text
 where assertion_no = :assertionNo
 order by part_no;
