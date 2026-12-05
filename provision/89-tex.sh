describe="Install what typesets Open Press's papers: teTeX 1.0 (LaTeX, BibTeX, dvips and pdfTeX, with the Type 1 outlines of Computer Modern) and GNU Ghostscript with its fonts; and sudo, by which Open Press runs them as a user of their own"

# Potato's own packages (guide, section 6). tetex-extra is not optional: it
# holds the Blue Sky Type 1 outlines of Computer Modern, without which the
# fonts reach a PDF as bitmaps. Ghostscript is GNU's 5.10, not Aladdin's,
# which is in non-free; it converts EPS figures to PDF for pdfTeX, and
# needs gsfonts (which it only recommends, and potato's apt does not
# install what is recommended) for any figure with words in it.
#
# TeX can be told to read any file by name, and Ghostscript reads any file
# a PostScript figure asks for, even with -dSAFER (tried 5 December 2026:
# a figure drew /etc/hostname). Open Press therefore runs them as the user
# typeset, who can read nothing of Open Press's, through sudo 1.6.2; the
# user and the rule in /etc/sudoers are made by Open Press's install
# script (step 99).

verify() {
  guest --via telnet --timeout 300 "$(cat provision/checks/tex.sh)"
}

apply() {
  guest_root --timeout 1800 '
    set -e
    DEBIAN_FRONTEND=noninteractive; export DEBIAN_FRONTEND
    apt-get -y install tetex-bin tetex-base tetex-extra gs gsfonts sudo >/dev/null'
}
