-- The statements of persons, accounts and registrations (note
-- ACCOUNT-1).  Times are the database's own.

-- name: registration.insert
insert into op_registration (registration_no, address, address_key, name,
                             password, token_digest, asked_at, expires_at)
values (nextval('op_registration_number'), :address, :addressKey, :name,
        :password, :tokenDigest,
        'now'::datetime, 'now'::datetime + :lifetime::timespan);

-- name: registration.byToken
-- One that can still be confirmed.  Whoever shows the same token
-- at the same moment waits here.
select registration_no, address, address_key, name, password
  from op_registration
 where token_digest = :tokenDigest
   and used_at is null
   and expires_at > 'now'::datetime
   for update;

-- name: registration.used
update op_registration set used_at = 'now'::datetime
 where registration_no = :registrationNo;

-- name: person.nextNumber
select nextval('op_person_number') as person_no;

-- name: person.insert
insert into op_person (person_no, name, made_at)
values (:personNo, :name, 'now'::datetime);

-- name: account.nextNumber
select nextval('op_account_number') as account_no;

-- name: account.insert
insert into op_account (account_no, person_no, address, address_key,
                        password, state)
values (:accountNo, :personNo, :address, :addressKey, :password, :state);

-- name: account.byAddress
select account_no, person_no, address, address_key, password, state
  from op_account where address_key = :addressKey;

-- name: account.byNumber
select account_no, person_no, address, address_key, password, state
  from op_account where account_no = :accountNo;

-- name: person.byNumber
select person_no, name from op_person where person_no = :personNo;

-- name: account.setPassword
update op_account set password = :password where account_no = :accountNo;

-- name: account.setState
update op_account set state = :state where account_no = :accountNo;

-- name: accountEvent.insert
insert into op_account_event (account_no, event, state, happened_at)
values (:accountNo, :event, :state, 'now'::datetime);

-- name: registration.sweep
-- Registrations never confirmed whose time ran out longer ago than
-- they are kept (HOUSE-1, 2.2).
delete from op_registration
 where used_at is null
   and expires_at <= 'now'::datetime - :age::timespan;
