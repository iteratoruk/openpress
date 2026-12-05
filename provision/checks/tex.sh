# Run in the guest. Passes when the machine can typeset as Open Press
# needs: an EPS figure with words in it is made a PDF by epstopdf
# (Ghostscript, with its own fonts); pdfLaTeX, with BibTeX, makes a PDF of
# a document that cites a work and includes the figure; and no font in
# that PDF is a bitmap (a Type 3 font), because bitmaps display badly:
# TeX's fonts are embedded as Type 1 outlines. dvips is there too, and
# sudo. Run as miles.
#
# dvips and Ghostscript are not the way to PDF here: GNU Ghostscript 5.10
# turns every Type 1 font it is given into a Type 3 font (tried 5 December
# 2026).
set -e
d=/tmp/tex-check.$$
mkdir $d
trap "rm -rf $d" 0
cd $d

cat > figure.eps <<'FIGURE'
%!PS-Adobe-2.0 EPSF-2.0
%%BoundingBox: 0 0 100 50
newpath 0 0 moveto 50 50 lineto 100 0 lineto stroke
/Times-Roman findfont 9 scalefont setfont 10 30 moveto (Label) show
showpage
FIGURE
cat > check.bib <<'BIB'
@book{knuth1984,
  author    = {Donald E. Knuth},
  title     = {The {\TeX}book},
  publisher = {Addison-Wesley},
  address   = {Reading, Massachusetts},
  year      = {1984}
}
BIB
cat > check.tex <<'TEX'
\documentclass[11pt,a4paper]{article}
\usepackage{graphicx}
\begin{document}
Some words in \emph{italic} and \textbf{bold}, as told by
\cite{knuth1984}.  $E = mc^2$.

\includegraphics{figure}

\bibliographystyle{plain}
\bibliography{check}
\end{document}
TEX

# epstopdf says nothing by its status of Ghostscript's errors.
epstopdf figure.eps > epstopdf.out 2>&1 || true
if grep "Error" epstopdf.out >/dev/null; then
  echo "Ghostscript could not draw the figure:"; head -1 epstopdf.out; exit 1
fi
grep /Font figure.pdf >/dev/null || { echo "the figure lost its words"; exit 1; }
pdflatex -interaction=batchmode check >/dev/null
bibtex check >/dev/null
pdflatex -interaction=batchmode check >/dev/null
pdflatex -interaction=batchmode check >/dev/null
grep "Knuth" check.bbl >/dev/null || { echo "BibTeX made no bibliography"; exit 1; }
head -c 5 check.pdf | grep "^%PDF-" >/dev/null || { echo "pdfLaTeX made no PDF"; exit 1; }
grep /FontFile check.pdf >/dev/null || { echo "no font is embedded as an outline"; exit 1; }
if grep /Type3 check.pdf >/dev/null; then echo "a font is embedded as a bitmap"; exit 1; fi

dvips -v </dev/null 2>&1 | grep "dvips" >/dev/null || { echo "no dvips"; exit 1; }

# Open Press runs TeX and Ghostscript as a user of their own, through sudo
# (note TYPESET-1): both will read any file their user can.
test -x /usr/bin/sudo || { echo "no sudo"; exit 1; }
