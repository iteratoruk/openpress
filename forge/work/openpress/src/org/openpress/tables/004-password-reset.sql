-- Change 4 of Open Press: forgotten passwords (note ACCOUNT-3).
-- Applied to a database once and never edited afterwards (note SQL-6
-- of iterator-sql).

-- name: password_reset_number
create sequence op_password_reset_number;

-- name: password_reset
-- One asking for the password of an account to be set anew.  The
-- token itself is never here, only its SHA-1.
create table op_password_reset (
    reset_no     int4 not null,
    account_no   int4 not null,
    address_key  text not null,
    token_digest text not null,
    asked_at     datetime not null,
    expires_at   datetime not null,
    used_at      datetime
);

-- name: password_reset_key
create unique index op_password_reset_key on op_password_reset (reset_no);

-- name: password_reset_token
create unique index op_password_reset_token
    on op_password_reset (token_digest);

-- name: password_reset_address
create index op_password_reset_address
    on op_password_reset (address_key, asked_at);
