# forge

Everything written for this project, as opposed to the machine it is written
on.

All of it was written in December 2026. The notices dated 2000, the notes
headed January 2000 and the initials in some comments belong to the
exercise, which is to write the program as it could have been written then.
They are not evidence of anything that happened in 2000. See `NOTICE` at the
top of the repository.

`work/` is the working copy: one directory per CVS module, read and edited
here on the host. Nothing in it is compiled here. `scripts/forge-push` copies
it to the build tree on the dev server (the guest), where it is built and
tested.

`cvsroot/` is a mirror of the CVS repository that lives on the dev server in
`/var/lib/cvs`. The repository there is the source of truth. The mirror
exists because the guest's disk is not in git: when the guest is rebuilt,
provisioning restores the repository from here. `scripts/forge-mirror`
refreshes it. Do not edit it by hand.

The cycle: edit in `work/`; `scripts/forge-push`; build and test in the guest
with `scripts/guest-run`; when the tests pass, `scripts/forge-cvs commit`;
`scripts/forge-mirror`; commit both directories to git.

git does not keep CVS's administrative directories. After a fresh clone,
`scripts/forge-attach` puts them back without touching any file.
