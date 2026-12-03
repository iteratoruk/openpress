-- Change 1 of the series "web": the table of sessions (note WEB-2,
-- section 4).  Applied to a database once and never edited
-- afterwards (note SQL-6 of iterator-sql).

-- name: session
-- One row for each session that has been begun and has not been
-- ended or swept away.  The identifier is 32 hexadecimal digits.
-- texts is an object literal of the texts the session holds.
create table web_session (
    identifier  char(32) not null primary key,
    begun       datetime not null,
    last_used   datetime not null,
    texts       text not null
);

-- name: sessionByLastUse
-- For sweeping.
create index web_session_last_used on web_session (last_used);
