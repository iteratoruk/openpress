#!/usr/bin/env bash
# Download the Blackdown Java 2 SDK 1.2.2 release candidates into dist/jdk/
# and verify them against the checksums Blackdown published beside them
# (jdk-1.2.2-RC4-glibc-2.1.2.md5 and jdk-1.2.2-RC3.md5 on the same mirror).
#
# The only surviving copies known are the Internet Archive's captures of
# ftp.tux.org, a Blackdown mirror. docs/INSTALL-NOTES.md has the provenance.
#
#   RC4  built 27 January 2000, on the mirrors 28 January 2000. The one in use.
#        Only the self-extracting .sh survives, not the .tar.bz2.
#   RC3  built 6 December 1999. Kept as the fallback.
set -euo pipefail
source "$(dirname "$0")/common.sh"

JDK="$ROOT/dist/jdk"
WAYBACK="https://web.archive.org/web"
MIRROR="http://ftp.tux.org/pub/java/JDK-1.2.2/i386"

# file   md5   capture-timestamp   directory-on-mirror
FILES="
jdk-1.2.2-RC4-linux-i386-glibc-2.1.2.sh 88d714fbb4ff60696e029126b54a6db5 20041228021751 rc4
jdk-1.2.2-RC3-linux-i386.tar.bz2        3a95c8b334dd90e742aa8772a56675b6 20041230043406 rc3
"

mkdir -p "$JDK"
fail=0
while read -r name sum stamp dir; do
  [ -n "$name" ] || continue
  dest="$JDK/$name"
  if [ ! -f "$dest" ]; then
    echo "fetching $name"
    # "id_" asks the archive for the original bytes, without its page banner.
    curl -fL -o "$dest" "$WAYBACK/${stamp}id_/$MIRROR/$dir/$name"
  fi
  got="$(md5_of "$dest")"
  if [ "$got" = "$sum" ]; then
    echo "ok       $name"
  else
    echo "MISMATCH $name (expected $sum, got $got)"; fail=1
  fi
done <<< "$FILES"

exit $fail
