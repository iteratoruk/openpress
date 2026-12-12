-- Change 11 of Open Press: authors' replies (note REVISE-1).
-- Applied to a database once and never edited afterwards (note SQL-6
-- of iterator-sql).

-- name: reply
-- What a reply has beside its assertion, whose text is the author's
-- words to the editors: the number of the decision it answers.
create table op_reply (
    assertion_no int4 not null,
    decision_no  int4 not null
);

-- name: reply_key
create unique index op_reply_key on op_reply (assertion_no);

-- name: reply_once
-- One reply to a decision.
create unique index op_reply_once on op_reply (decision_no);

-- name: reply_no_update
create rule op_reply_no_update as on update to op_reply
    do instead insert into op_refusal values ('update of op_reply');

-- name: reply_no_delete
create rule op_reply_no_delete as on delete to op_reply
    do instead insert into op_refusal values ('delete from op_reply');
