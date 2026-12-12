-- The statements of a forgotten password (note ACCOUNT-3).  Times are
-- the database's own.

-- name: reset.lettersSince
select count(*) as letters
  from op_password_reset
 where address_key = :addressKey
   and asked_at > 'now'::datetime - :counted::timespan;

-- name: reset.insert
insert into op_password_reset (reset_no, account_no, address_key,
                               token_digest, asked_at, expires_at)
values (nextval('op_password_reset_number'), :accountNo, :addressKey,
        :tokenDigest, 'now'::datetime, 'now'::datetime + :lifetime::timespan);

-- name: reset.byToken
-- One that can still be used.  Whoever shows the same token at the
-- same moment waits here.
select reset_no, account_no
  from op_password_reset
 where token_digest = :tokenDigest
   and used_at is null
   and expires_at > 'now'::datetime
   for update;

-- name: reset.usable
select count(*) as letters
  from op_password_reset
 where token_digest = :tokenDigest
   and used_at is null
   and expires_at > 'now'::datetime;

-- name: reset.spent
-- Every reset of the account that was still to be used.
update op_password_reset set used_at = 'now'::datetime
 where account_no = :accountNo and used_at is null;

-- name: reset.sweep
-- Askings whose link ran out longer ago than they are kept, used or
-- not (HOUSE-1, 2.4).
delete from op_password_reset
 where expires_at <= 'now'::datetime - :age::timespan;
