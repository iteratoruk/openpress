-- The statements of the record of typesettings (note TYPESET-1).

-- name: typesetting.next
select nextval('op_typesetting_number') as typesetting_no;

-- name: typesetting.insert
insert into op_typesetting (typesetting_no, work_no, revision_no, outcome,
                            reason, proof, pages, typeset_at)
values (:typesettingNo, :workNo, :revisionNo, :outcome,
        :reason, :proof, :pages, 'now'::datetime);

-- name: typesetting.numbered
select * from op_typesetting where typesetting_no = :typesettingNo;

-- name: typesetting.latest
-- The latest typesetting of a revision.
select * from op_typesetting
 where work_no = :workNo and revision_no = :revisionNo
 order by typesetting_no desc
 limit 1;
