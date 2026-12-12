-- The statements of iterator-queue (note QUEUE-1).  An application
-- lists this file with its own when it makes its mapper.

-- name: queue.put
insert into job (queue, correlation, content_type, body, state, attempts)
values (:queue, :correlation, :contentType, :body, 'waiting', 0);

-- name: queue.next
-- The job a claimer would take next, and whether its time has come.
-- A job still claimed is one whose outcome was never recorded.
select sequence, queue, correlation, content_type, body, state,
       attempts, trouble,
       (not_before is null or not_before <= 'now'::datetime) as due
  from job
 where queue = :queue and state in ('waiting', 'claimed')
 order by sequence
 limit 1;

-- name: queue.claim
update job set state = 'claimed'
 where sequence = :sequence and state in ('waiting', 'claimed');

-- name: queue.done
update job set state = 'done', finished_at = 'now'::datetime
 where sequence = :sequence and state = 'claimed';

-- name: queue.retry
update job
   set state = 'waiting', attempts = attempts + 1, trouble = :trouble,
       not_before = 'now'::datetime + :retryAfter::timespan
 where sequence = :sequence and state = 'claimed';

-- name: queue.fail
update job
   set state = 'failed', attempts = attempts + 1, trouble = :trouble,
       finished_at = 'now'::datetime
 where sequence = :sequence and state = 'claimed';

-- name: queue.sweep
-- The done jobs of every queue finished longer ago than they are kept
-- (section 8).  Failed jobs stay.
delete from job
 where state = 'done' and finished_at <= 'now'::datetime - :age::timespan;
