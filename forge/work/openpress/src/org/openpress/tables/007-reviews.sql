-- Change 7 of Open Press: asking people to review a paper (note
-- REVIEW-1).  Applied to a database once and never edited afterwards
-- (note SQL-6 of iterator-sql).

-- name: review_request_number
create sequence op_review_request_number;

-- name: review_request
-- One asking of one person to review one work, and their answer once
-- they give it.  The token itself is never here, only its SHA-1.
-- asked_by is the editor; person_no and answered_as are the person
-- who answered and their name as it then was.  (6.5 refuses a row
-- whose check comes to null, so the check says that null will do.)
create table op_review_request (
    request_no   int4 not null,
    work_no      int4 not null,
    asked_by     int4 not null,
    name         text not null,
    address      text not null,
    address_key  text not null,
    token_digest text not null,
    asked_at     datetime not null,
    expires_at   datetime not null,
    answer       text constraint an_answer_is_agreed_or_declined
                 check (answer is null or answer = 'agreed'
                        or answer = 'declined'),
    answered_at  datetime,
    person_no    int4,
    answered_as  text
);

-- name: review_request_key
create unique index op_review_request_key
    on op_review_request (request_no);

-- name: review_request_token
create unique index op_review_request_token
    on op_review_request (token_digest);

-- name: review_request_work
create index op_review_request_work on op_review_request (work_no);

-- name: review_request_person
create index op_review_request_person on op_review_request (person_no);

-- name: review_request_no_delete
create rule op_review_request_no_delete as on delete to op_review_request
    do instead insert into op_refusal
    values ('delete from op_review_request');
