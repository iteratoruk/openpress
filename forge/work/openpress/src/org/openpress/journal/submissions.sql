-- The statements of submission (note SUBMIT-1).

-- name: submission.insert
insert into op_submission (work_no, journal_no, person_no, submitted_at)
values (:workNo, :journalNo, :personNo, 'now'::datetime);

-- name: submission.ofWork
-- With the title and number of the latest revision of the work.
select s.work_no, w.handle, r.title, r.revision_no, s.journal_no,
       j.code as journal_code, j.title as journal_title,
       s.person_no, p.name as submitter, s.submitted_at
  from op_submission s, op_work w, op_revision r, op_journal j,
       op_person p
 where s.work_no = :workNo
   and w.work_no = s.work_no
   and r.work_no = s.work_no
   and r.revision_no = (select max(x.revision_no) from op_revision x
                         where x.work_no = s.work_no)
   and j.journal_no = s.journal_no
   and p.person_no = s.person_no;

-- name: submission.ofPerson
-- The latest first.
select s.work_no, w.handle, r.title, s.journal_no,
       j.code as journal_code, j.title as journal_title,
       s.person_no, p.name as submitter, s.submitted_at
  from op_submission s, op_work w, op_revision r, op_journal j,
       op_person p
 where s.person_no = :personNo
   and w.work_no = s.work_no
   and r.work_no = s.work_no
   and r.revision_no = (select max(x.revision_no) from op_revision x
                         where x.work_no = s.work_no)
   and j.journal_no = s.journal_no
   and p.person_no = s.person_no
 order by s.submitted_at desc, s.work_no desc;

-- name: submission.toJournal
-- The latest first, with the title and number of the latest revision
-- of each work (EDITOR-1, 3.3).
select s.work_no, w.handle, r.title, r.revision_no, s.journal_no,
       j.code as journal_code, j.title as journal_title,
       s.person_no, p.name as submitter, s.submitted_at
  from op_submission s, op_work w, op_revision r, op_journal j,
       op_person p
 where s.journal_no = :journalNo
   and w.work_no = s.work_no
   and r.work_no = s.work_no
   and r.revision_no = (select max(x.revision_no) from op_revision x
                         where x.work_no = s.work_no)
   and j.journal_no = s.journal_no
   and p.person_no = s.person_no
 order by s.submitted_at desc, s.work_no desc;
