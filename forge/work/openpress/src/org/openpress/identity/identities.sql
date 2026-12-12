-- The statements of identity (note IDENT-1).  Identities also uses
-- those of the accounts, the works, the journals, the decisions and
-- the issues.

-- name: attribution.ofArticle
-- The byline of the revision of a work that was published.
select b.work_no, b.revision_no, b.place, b.name, b.affiliation
  from op_article a, op_byline b
 where a.work_no = :workNo
   and b.work_no = a.work_no
   and b.revision_no = a.revision_no
 order by b.place;

-- name: identification.nextNumber
select nextval('op_identification_number') as identification_no;

-- name: identification.insert
insert into op_identification (identification_no, work_no, revision_no,
                               place, person_no, made_by, made_at)
values (:identificationNo, :workNo, :revisionNo, :place, :personNo,
        :madeBy, 'now'::datetime);

-- name: identification.standing
-- The latest identification of each place of a work.
select i.identification_no, i.work_no, i.revision_no, i.place,
       i.person_no, i.made_by, i.made_at
  from op_identification i
 where i.work_no = :workNo
   and i.identification_no =
       (select max(j.identification_no) from op_identification j
         where j.work_no = i.work_no and j.place = i.place)
 order by i.place;

-- name: identification.articles
-- The published works with a place that is now identified with one
-- record, the latest published first.  One the person has objected
-- to is left out until an editor has answered (IDENT-2, 5.2).
select distinct a.work_no, a.published_at
  from op_identification i, op_article a
 where i.person_no = :personNo
   and a.work_no = i.work_no
   and i.identification_no =
       (select max(j.identification_no) from op_identification j
         where j.work_no = i.work_no and j.place = i.place)
   and not exists
       (select 1 from op_objection o
         where o.identification_no = i.identification_no
           and not exists (select 1 from op_objection_outcome u
                            where u.objection_no = o.objection_no))
 order by a.published_at desc, a.work_no desc;

-- name: personRecord.byNumber
select p.person_no, p.name, h.handle, h.given_at
  from op_person p, op_person_handle h
 where p.person_no = :personNo
   and h.person_no = p.person_no;

-- name: personRecord.byHandle
select p.person_no, p.name, h.handle, h.given_at
  from op_person p, op_person_handle h
 where h.handle = :handle
   and p.person_no = h.person_no;

-- name: personHandle.nextNumber
select nextval('op_person_handle_number') as number;

-- name: personHandle.insert
insert into op_person_handle (person_no, handle, given_at)
values (:personNo, :handle, 'now'::datetime);

-- name: identification.account
-- The account of a person, if they have one that is in use.
select account_no, person_no, address, address_key, password, state
  from op_account
 where person_no = :personNo
   and state = 'active';

-- name: attribution.ofRevision
-- The byline of one revision of a work (IDENT-2, 3.2).
select work_no, revision_no, place, name, affiliation
  from op_byline
 where work_no = :workNo
   and revision_no = :revisionNo
 order by place;

-- name: proposal.nextNumber
select nextval('op_proposal_number') as proposal_no;

-- name: proposal.insert
insert into op_proposal (proposal_no, work_no, revision_no, place, who,
                         person_no, name, made_by, made_at)
values (:proposalNo, :workNo, :revisionNo, :place, :who, :personNo, :name,
        :madeBy, 'now'::datetime);

-- name: proposal.standing
-- The latest proposal of each place of a revision.
select r.proposal_no, r.work_no, r.revision_no, r.place, r.who,
       r.person_no, r.name, r.made_by, r.made_at
  from op_proposal r
 where r.work_no = :workNo
   and r.revision_no = :revisionNo
   and r.proposal_no =
       (select max(s.proposal_no) from op_proposal s
         where s.work_no = r.work_no
           and s.revision_no = r.revision_no
           and s.place = r.place)
 order by r.place;

-- name: claim.nextNumber
select nextval('op_claim_number') as claim_no;

-- name: claim.insert
insert into op_claim (claim_no, work_no, revision_no, place, person_no,
                      made_at)
values (:claimNo, :workNo, :revisionNo, :place, :personNo, 'now'::datetime);

-- name: claim.waiting
-- The claims of the names of a work that no editor has answered.
select c.claim_no, c.work_no, c.revision_no, c.place, c.person_no,
       c.made_at, p.name as person_name
  from op_claim c, op_person p
 where c.work_no = :workNo
   and p.person_no = c.person_no
   and not exists (select 1 from op_claim_outcome o
                    where o.claim_no = c.claim_no)
 order by c.place;

-- name: claim.declined
-- The claims of one person of one name that were declined.
select c.claim_no
  from op_claim c, op_claim_outcome o
 where c.work_no = :workNo
   and c.place = :place
   and c.person_no = :personNo
   and o.claim_no = c.claim_no
   and o.outcome = 'declined';

-- name: claimOutcome.insert
insert into op_claim_outcome (claim_no, outcome, answered_by, answered_at)
values (:claimNo, :outcome, :answeredBy, 'now'::datetime);

-- name: objection.nextNumber
select nextval('op_objection_number') as objection_no;

-- name: objection.insert
insert into op_objection (objection_no, identification_no, person_no,
                          words, made_at)
values (:objectionNo, :identificationNo, :personNo, :words,
        'now'::datetime);

-- name: objection.open
-- The objections to identifications of a work that no editor has
-- answered.
select o.objection_no, o.identification_no, o.person_no, o.words,
       o.made_at
  from op_objection o, op_identification i
 where i.work_no = :workNo
   and o.identification_no = i.identification_no
   and not exists (select 1 from op_objection_outcome u
                    where u.objection_no = o.objection_no);

-- name: objection.ofIdentification
select objection_no, identification_no, person_no, words, made_at
  from op_objection
 where identification_no = :identificationNo;

-- name: objectionOutcome.ofObjection
select objection_no, outcome, reason, answered_by
  from op_objection_outcome
 where objection_no = :objectionNo;

-- name: objectionOutcome.insert
insert into op_objection_outcome (objection_no, outcome, reason,
                                  answered_by, answered_at)
values (:objectionNo, :outcome, :reason, :answeredBy, 'now'::datetime);

-- name: sameness.nextNumber
select nextval('op_sameness_number') as statement_no;

-- name: sameness.insert
insert into op_sameness (statement_no, one_no, other_no, ground, claim_no,
                         made_by, made_at)
values (:statementNo, :oneNo, :otherNo, :ground, :claimNo, :madeBy,
        'now'::datetime);

-- name: sameness.standing
-- The statements that name a record and stand (IDENT-3, 3.1).
select s.statement_no, s.one_no, s.other_no, s.ground, s.claim_no,
       s.made_by, s.made_at
  from op_sameness s
 where (s.one_no = :oneNo or s.other_no = :oneNo)
   and not exists (select 1 from op_difference d
                    where d.statement_no = s.statement_no)
 order by s.statement_no;

-- name: sameness.numbered
-- One statement, if it stands.
select s.statement_no, s.one_no, s.other_no, s.ground, s.claim_no,
       s.made_by, s.made_at
  from op_sameness s
 where s.statement_no = :statementNo
   and not exists (select 1 from op_difference d
                    where d.statement_no = s.statement_no);

-- name: difference.insert
insert into op_difference (statement_no, made_by, made_at)
values (:statementNo, :madeBy, 'now'::datetime);

-- name: sameness.together
-- The works in which two records both stand identified.
select i.work_no
  from op_identification i, op_identification k
 where i.person_no = :oneNo
   and k.person_no = :otherNo
   and k.work_no = i.work_no
   and i.identification_no =
       (select max(j.identification_no) from op_identification j
         where j.work_no = i.work_no and j.place = i.place)
   and k.identification_no =
       (select max(j.identification_no) from op_identification j
         where j.work_no = k.work_no and j.place = k.place);

-- name: recordClaim.nextNumber
select nextval('op_record_claim_number') as claim_no;

-- name: recordClaim.insert
insert into op_record_claim (claim_no, record_no, person_no, made_at)
values (:claimNo, :recordNo, :personNo, 'now'::datetime);

-- name: recordClaim.waiting
-- The claim of a record that no editor has answered.
select c.claim_no, c.record_no, c.person_no, c.made_at,
       p.name as person_name
  from op_record_claim c, op_person p
 where c.record_no = :recordNo
   and p.person_no = c.person_no
   and not exists (select 1 from op_record_claim_outcome o
                    where o.claim_no = c.claim_no);

-- name: recordClaim.declined
select c.claim_no
  from op_record_claim c, op_record_claim_outcome o
 where c.record_no = :recordNo
   and c.person_no = :personNo
   and o.claim_no = c.claim_no
   and o.outcome = 'declined';

-- name: recordClaimOutcome.insert
insert into op_record_claim_outcome (claim_no, outcome, answered_by,
                                     answered_at)
values (:claimNo, :outcome, :answeredBy, 'now'::datetime);
