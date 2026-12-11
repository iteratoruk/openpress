-- The statements of citations (note CITE-3).

-- name: citedHandle.insert
insert into op_cited_handle (typesetting_no, place, handle)
values (:typesettingNo, :place, :handle);

-- name: citation.ofCited
-- The published articles that cite a work: those whose passed
-- typesetting names its handle, the work itself and the articles
-- whose text is withheld left out, the first published first.
select distinct a.work_no as citing_work_no,
       w.work_no as cited_work_no, a.published_at
  from op_work w, op_cited_handle c, op_article a
 where w.work_no = :citedWorkNo
   and c.handle = w.handle
   and a.typesetting_no = c.typesetting_no
   and a.work_no <> w.work_no
   and not exists (select 1 from op_withholding h
                    where h.work_no = a.work_no)
 order by a.published_at, a.work_no;
