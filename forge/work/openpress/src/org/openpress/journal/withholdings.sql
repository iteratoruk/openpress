-- The statements of withholding (note WITHHOLD-1).  Withholdings
-- also uses those of the works, the decisions and the journals.

-- name: withholding.insert
insert into op_withholding (work_no, statement, withheld_at)
values (:workNo, :statement, 'now'::datetime);

-- name: withholding.ofWork
select work_no, statement, withheld_at
  from op_withholding
 where work_no = :workNo;
