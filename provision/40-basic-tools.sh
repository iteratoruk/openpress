describe="Install the C compiler, make, CVS and Python 1.5.2 from potato"

verify() {
  guest '
    set -e
    cd /tmp
    printf "#include <stdio.h>\nint main(void) { printf(\"built\\\\n\"); return 0; }\n" > provision-check.c
    make provision-check >/dev/null
    test "`./provision-check`" = built
    rm -f provision-check provision-check.c
    cvs --version >/dev/null
    python -c "import sys; sys.exit(sys.version[:5] != \"1.5.2\")"'
}

apply() {
  # gcc only recommends libc6-dev, but can build nothing without it.
  guest_root --timeout 1800 '
    DEBIAN_FRONTEND=noninteractive; export DEBIAN_FRONTEND
    apt-get -y install gcc libc6-dev make cvs python-base'
}
