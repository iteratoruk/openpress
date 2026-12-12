-- Change 2 of Open Press: persons, accounts and registrations (note
-- ACCOUNT-1).  Applied to a database once and never edited
-- afterwards (note SQL-6 of iterator-sql).

-- name: person_number
create sequence op_person_number;

-- name: person
-- A human being as we know them.  The number never changes.
create table op_person (
    person_no   int4 not null,
    name        text not null,
    made_at     datetime not null
);

-- name: person_key
create unique index op_person_key on op_person (person_no);

-- name: account_number
create sequence op_account_number;

-- name: account
-- How one person signs in.  address is as its owner wrote it and
-- address_key the same in small letters, by which it is found.
-- password is a digest (ACCOUNT-1, 7.4), never a password.
create table op_account (
    account_no  int4 not null,
    person_no   int4 not null,
    address     text not null,
    address_key text not null,
    password    text not null,
    state       text not null
);

-- name: account_key
create unique index op_account_key on op_account (account_no);

-- name: account_person
-- A person has at most one account.
create unique index op_account_person on op_account (person_no);

-- name: account_address
create unique index op_account_address on op_account (address_key);

-- name: account_event
-- What has happened to each account, in order.  It is the record;
-- op_account.state is kept beside it for convenience.
create table op_account_event (
    sequence    serial,
    account_no  int4 not null,
    event       text not null,
    state       text not null,
    happened_at datetime not null
);

-- name: account_event_no_update
create rule op_account_event_no_update as on update to op_account_event
    do instead insert into op_refusal values ('update of op_account_event');

-- name: account_event_no_delete
create rule op_account_event_no_delete as on delete to op_account_event
    do instead insert into op_refusal values ('delete from op_account_event');

-- name: registration_number
-- (Not a serial column: 6.5 would cut the name of its sequence
-- short at 31 characters.)
create sequence op_registration_number;

-- name: registration
-- One asking for an account.  token_digest is the SHA-1 of the token
-- that was sent to the address; the token itself is not kept.
-- used_at is null until the registration is confirmed or set aside.
create table op_registration (
    registration_no int4 not null,
    address         text not null,
    address_key     text not null,
    name            text not null,
    password        text not null,
    token_digest    text not null,
    asked_at        datetime not null,
    expires_at      datetime not null,
    used_at         datetime
);

-- name: registration_token
create unique index op_registration_token on op_registration (token_digest);

-- name: registration_key
create unique index op_registration_key on op_registration (registration_no);
