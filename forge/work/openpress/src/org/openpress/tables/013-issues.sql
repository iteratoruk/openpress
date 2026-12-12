-- Change 13 of Open Press: issues and articles (note PUBLISH-1).
-- Applied to a database once and never edited afterwards (note SQL-6
-- of iterator-sql).

-- name: issue_number
create sequence op_issue_number;

-- name: issue
-- An issue of a journal.  The latest of a journal is its open issue.
create table op_issue (
    issue_no   int4 not null,
    journal_no int4 not null,
    volume     int4 not null check (volume > 0),
    issue      int4 not null check (issue > 0),
    year       int4 not null,
    opened_at  datetime not null,
    opened_by  int4 not null
);

-- name: issue_key
create unique index op_issue_key on op_issue (issue_no);

-- name: issue_place
create unique index op_issue_place on op_issue (journal_no, volume, issue);

-- name: issue_no_update
create rule op_issue_no_update as on update to op_issue
    do instead insert into op_refusal values ('update of op_issue');

-- name: issue_no_delete
create rule op_issue_no_delete as on delete to op_issue
    do instead insert into op_refusal values ('delete from op_issue');

-- name: article
-- A work published in an issue: the revision and the typesetting that
-- were passed for press, and its number among the articles of the
-- volume.  The journal and the volume are those of the issue, written
-- again here so that no number can be used twice.
create table op_article (
    work_no        int4 not null,
    issue_no       int4 not null,
    journal_no     int4 not null,
    volume         int4 not null,
    article        int4 not null check (article > 0),
    revision_no    int4 not null,
    typesetting_no int4 not null,
    published_at   datetime not null,
    published_by   int4 not null
);

-- name: article_key
-- A work is published once.
create unique index op_article_key on op_article (work_no);

-- name: article_number
create unique index op_article_number
    on op_article (journal_no, volume, article);

-- name: article_issue
create index op_article_issue on op_article (issue_no);

-- name: article_no_update
create rule op_article_no_update as on update to op_article
    do instead insert into op_refusal values ('update of op_article');

-- name: article_no_delete
create rule op_article_no_delete as on delete to op_article
    do instead insert into op_refusal values ('delete from op_article');
