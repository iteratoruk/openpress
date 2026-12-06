-- The statements of issues and of publication (note PUBLISH-1).
-- Issues and Publications also use those of the journals, the
-- decisions and the passings.

-- name: issue.hold
-- Whoever opens an issue of the journal or publishes in it second
-- waits here until the first has finished.
select journal_no, code, title from op_journal
 where journal_no = :journalNo
   for update;

-- name: issue.insert
insert into op_issue (issue_no, journal_no, volume, issue, year,
                      opened_at, opened_by)
values (nextval('op_issue_number'), :journalNo, :volume, :issue, :year,
        'now'::datetime, :openedBy);

-- name: issue.ofJournal
-- The issues of a journal, the latest first: the first is the open
-- issue.
select i.issue_no, i.journal_no, j.code as journal_code,
       j.title as journal_title, i.volume, i.issue, i.year,
       i.opened_at, i.opened_by
  from op_issue i, op_journal j
 where i.journal_no = :journalNo
   and j.journal_no = i.journal_no
 order by i.issue_no desc;

-- name: issue.articles
-- How many articles an issue has.
select count(*) as articles from op_article where issue_no = :issueNo;

-- name: article.insert
insert into op_article (work_no, issue_no, journal_no, volume, article,
                        revision_no, typesetting_no, published_at,
                        published_by)
values (:workNo, :issueNo, :journalNo, :volume, :article, :revisionNo,
        :typesettingNo, 'now'::datetime, :publishedBy);

-- name: article.inVolume
-- How many articles a volume has, which is the number of its last.
select count(*) as article
  from op_article
 where journal_no = :journalNo
   and volume = :volume;

-- name: article.ofWork
select a.work_no, w.handle, a.issue_no, a.journal_no,
       j.code as journal_code, j.title as journal_title, a.volume,
       i.issue, i.year, a.article, a.revision_no, a.typesetting_no,
       t.proof, t.pages, a.published_at, a.published_by, r.title
  from op_article a, op_work w, op_journal j, op_issue i,
       op_typesetting t, op_revision r
 where a.work_no = :workNo
   and w.work_no = a.work_no
   and j.journal_no = a.journal_no
   and i.issue_no = a.issue_no
   and t.typesetting_no = a.typesetting_no
   and r.work_no = a.work_no
   and r.revision_no = a.revision_no;

-- name: article.ofIssue
-- The articles of an issue in the order of their numbers.
select a.work_no, w.handle, a.issue_no, a.journal_no,
       j.code as journal_code, j.title as journal_title, a.volume,
       i.issue, i.year, a.article, a.revision_no, a.typesetting_no,
       t.proof, t.pages, a.published_at, a.published_by, r.title
  from op_article a, op_work w, op_journal j, op_issue i,
       op_typesetting t, op_revision r
 where a.issue_no = :issueNo
   and w.work_no = a.work_no
   and j.journal_no = a.journal_no
   and i.issue_no = a.issue_no
   and t.typesetting_no = a.typesetting_no
   and r.work_no = a.work_no
   and r.revision_no = a.revision_no
 order by a.article;

-- name: article.authors
-- The names in the byline of a revision, in their order.
select name from op_byline
 where work_no = :workNo
   and revision_no = :revisionNo
 order by place;
