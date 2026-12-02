#!/usr/bin/env bash
# Download JUnit 2 into dist/junit/ and verify it.
#
# JUnit 2 is Erich Gamma and Kent Beck's release of 8 January 1999 (its
# README says "01/08/98"; every file in it is dated 1999). JUnit 3.2 of
# 25 January 2000 also survives and was passed over: a shop that took up
# unit testing early would not have changed its test framework in the last
# week before the target date.
#
# No checksum was ever published for it. The sum below is of the one copy
# known, the Internet Archive's capture of SourceForge's download server,
# taken in 2006; the dates inside the archive are the evidence for its age.
# docs/INSTALL-NOTES.md has the provenance.
set -euo pipefail
source "$(dirname "$0")/common.sh"

JUNIT="$ROOT/dist/junit"
name=junit2.zip
sum=692e821f5646b0b4e8fcb76aa623d26a
url="https://web.archive.org/web/20061128071957id_/http://download.sourceforge.net:80/junit/junit2.zip"

mkdir -p "$JUNIT"
dest="$JUNIT/$name"
if [ ! -f "$dest" ]; then
  echo "fetching $name"
  # "id_" asks the archive for the original bytes, without its page banner.
  curl -fL -o "$dest" "$url"
fi
got="$(md5_of "$dest")"
if [ "$got" = "$sum" ]; then
  echo "ok       $name"
else
  echo "MISMATCH $name (expected $sum, got $got)"; exit 1
fi
