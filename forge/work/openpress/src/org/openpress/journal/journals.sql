-- The statements of journals and their editors (note SUBMIT-1).

-- name: journal.insert
insert into op_journal (journal_no, code, title, founded_at)
values (nextval('op_journal_number'), :code, :title, 'now'::datetime);

-- name: journal.byCode
select journal_no, code, title, founded_at
  from op_journal where code = :code;

-- name: journal.all
select journal_no, code, title, founded_at
  from op_journal order by title, code;

-- name: editor.account
-- The person of an active account, by the address in small letters.
select person_no
  from op_account
 where address_key = :address
   and state = 'active';

-- name: editor.one
select journal_no, person_no, appointed_at
  from op_journal_editor
 where journal_no = :journalNo and person_no = :personNo;

-- name: editor.insert
insert into op_journal_editor (journal_no, person_no, appointed_at)
values (:journalNo, :personNo, 'now'::datetime);

-- name: editor.ofJournal
select e.journal_no, e.person_no, p.name, a.address, e.appointed_at
  from op_journal_editor e, op_person p, op_account a
 where e.journal_no = :journalNo
   and p.person_no = e.person_no
   and a.person_no = e.person_no
 order by p.name;

-- name: journal.editedBy
-- The journals a person edits, in order of title (EDITOR-1, 4).
select j.journal_no, j.code, j.title, j.founded_at
  from op_journal j, op_journal_editor e
 where e.person_no = :personNo
   and j.journal_no = e.journal_no
 order by j.title, j.code;
