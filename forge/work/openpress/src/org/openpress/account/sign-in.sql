-- The statements of signing in (note ACCOUNT-2).  Times are the
-- database's own.

-- name: signIn.lastAccepted
-- No row is ever missing: with no accepted attempt the number is null.
select max(attempt_no) as attempt_no
  from op_sign_in_attempt
 where address_key = :addressKey and accepted;

-- name: signIn.failuresSince
select count(*) as failures
  from op_sign_in_attempt
 where address_key = :addressKey
   and not accepted
   and attempt_no > :attemptNo
   and happened_at > 'now'::datetime - :counted::timespan;

-- name: signIn.insert
insert into op_sign_in_attempt (attempt_no, address_key, accepted, happened_at)
values (nextval('op_sign_in_number'), :addressKey, :accepted, 'now'::datetime);

-- name: signIn.sweep
-- Attempts made longer ago than they are kept (HOUSE-1, 2.3).
delete from op_sign_in_attempt
 where happened_at <= 'now'::datetime - :age::timespan;
