-- Change 9 of Open Press: reviews returned (note REVIEW-2).  Applied
-- to a database once and never edited afterwards (note SQL-6 of
-- iterator-sql).

-- name: review
-- What a review has beside its assertion, whose text is the report.
-- The note is for the editors of the work alone.
create table op_review (
    assertion_no   int4 not null,
    request_no     int4 not null,
    recommendation text not null
                   constraint a_recommendation_is_one_of_three
                   check (recommendation = 'accept'
                          or recommendation = 'revise'
                          or recommendation = 'reject'),
    note           text
);

-- name: review_key
create unique index op_review_key on op_review (assertion_no);

-- name: review_request
-- A request is answered by one review.
create unique index op_review_request_once on op_review (request_no);

-- name: review_no_update
create rule op_review_no_update as on update to op_review
    do instead insert into op_refusal values ('update of op_review');

-- name: review_no_delete
create rule op_review_no_delete as on delete to op_review
    do instead insert into op_refusal values ('delete from op_review');
