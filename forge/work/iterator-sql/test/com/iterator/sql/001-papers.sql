-- The first change of the series the tests keep beside them.

-- name: paper
create table mig_paper (id int4, title text);

-- name: first
insert into mig_paper (id, title) values (1, 'On Small Particles');
