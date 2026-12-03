-- The statements of the sessions kept in the database (note WEB-2,
-- section 4).  Times are the database's own throughout.

-- name: session.find
-- A session that has not ended; stale says whether its time of last
-- use is more than a minute old and wants writing.
select identifier, texts,
       (last_used < 'now'::datetime - '60 seconds'::timespan) as stale
  from web_session
 where identifier = :identifier
   and last_used > 'now'::datetime - :idle::timespan;

-- name: session.used
update web_session set last_used = 'now' where identifier = :identifier;

-- name: session.begin
insert into web_session (identifier, begun, last_used, texts)
values (:identifier, 'now', 'now', :texts);

-- name: session.keep
update web_session set texts = :texts, last_used = 'now'
 where identifier = :identifier;

-- name: session.end
delete from web_session where identifier = :identifier;

-- name: session.sweep
delete from web_session
 where last_used <= 'now'::datetime - :idle::timespan;
