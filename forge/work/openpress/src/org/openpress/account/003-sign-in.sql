-- Change 3 of Open Press: attempts to sign in (note ACCOUNT-2).
-- Applied to a database once and never edited afterwards (note SQL-6
-- of iterator-sql).

-- name: sign_in_number
create sequence op_sign_in_number;

-- name: sign_in_attempt
-- One giving of an address and a password, right or wrong.  The
-- address is as it was typed, in small letters, whether or not it
-- has an account; the password is never here.
create table op_sign_in_attempt (
    attempt_no  int4 not null,
    address_key text not null,
    accepted    bool not null,
    happened_at datetime not null
);

-- name: sign_in_attempt_key
create unique index op_sign_in_attempt_key on op_sign_in_attempt (attempt_no);

-- name: sign_in_attempt_address
create index op_sign_in_attempt_address
    on op_sign_in_attempt (address_key, attempt_no);

-- name: sign_in_attempt_no_update
-- What was attempted is not altered.  Old attempts may be removed.
create rule op_sign_in_attempt_no_update as on update to op_sign_in_attempt
    do instead insert into op_refusal values ('update of op_sign_in_attempt');
