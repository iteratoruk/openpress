#!/usr/bin/env bash
# Download Tomcat 3.0, binary and source, into dist/tomcat/ and verify them.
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

#
# The source bundle of the same release is fetched too, for the one class
# that step 98-tomcat-mapping mends. All 1216 of its files are dated
# 15 December 1999 and its directory entries 16 March 2000, as in the
# binary archive.
TOMCAT="$ROOT/dist/tomcat"
base="https://archive.apache.org/dist/tomcat/tomcat-3/archive/v3.0"

fetch() {  # NAME MD5 URL
  local dest="$TOMCAT/$1"
  if [ ! -f "$dest" ]; then
    echo "fetching $1"
    curl -fL -o "$dest" "$3"
  fi
  local got
  got="$(md5_of "$dest")"
  if [ "$got" = "$2" ]; then
    echo "ok       $1"
  else
    echo "MISMATCH $1 (expected $2, got $got)"; exit 1
  fi
}

mkdir -p "$TOMCAT"
fetch tomcat.tar.gz 44fde5f06fa9bd9087b197b2cd9551f1 "$base/bin/tomcat.tar.gz"
fetch jakarta-tomcat-src.tar.gz 7f469f0f753771d125188e8cdcf2eca6 "$base/src/jakarta-tomcat.tar.gz"
