#!/usr/bin/env bash
# Download Tomcat 3.0 into dist/tomcat/ and verify it.
#
# Tomcat 3.0 is the first release of the Jakarta project's servlet
# container, for Servlet 2.2 and JSP 1.1. Every file in this archive is
# dated 15 December 1999, its README carries "$Id: readme,v 1.7 1999/12/15",
# and every class in webserver.jar, servlet.jar and jasper.jar has that date
# (xml.jar, Sun's parser, is of 21 May 1999). Only the directory entries of
# the archive are later, 16 March 2000: the tarball was rolled again then
# round the same files. The copy is the Apache Software Foundation's own
# archive, where the file's date is that of a move in April 2000.
#
# No checksum was published with it. The sum below is of that copy, taken
# on 2 December 2026; the dates inside are the evidence for its age.
# docs/INSTALL-NOTES.md has the provenance.
set -euo pipefail
source "$(dirname "$0")/common.sh"

TOMCAT="$ROOT/dist/tomcat"
name=tomcat.tar.gz
sum=44fde5f06fa9bd9087b197b2cd9551f1
url="https://archive.apache.org/dist/tomcat/tomcat-3/archive/v3.0/bin/tomcat.tar.gz"

mkdir -p "$TOMCAT"
dest="$TOMCAT/$name"
if [ ! -f "$dest" ]; then
  echo "fetching $name"
  curl -fL -o "$dest" "$url"
fi
got="$(md5_of "$dest")"
if [ "$got" = "$sum" ]; then
  echo "ok       $name"
else
  echo "MISMATCH $name (expected $sum, got $got)"; exit 1
fi
