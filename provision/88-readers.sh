describe="Install what a reader and a checker of Open Press use: Lynx, James Clark's nsgmls with the HTML 4.01 DTDs, and mutt"

# Open Press's pages must be readable in Lynx and be valid HTML 4.01 (WCAG
# 1.0, checkpoint 3.2), and its letters are read in a terminal. These are
# potato's own packages. nsgmls is the parser the W3C's validation service
# ran at the time. Potato's archive offers no Pine to install, only its
# documentation, so mutt reads the kept mail: as root, mutt -f /var/mail/kept.

verify() {
  guest --via telnet --timeout 120 "$(cat provision/checks/readers.sh)"
}

apply() {
  guest_root --timeout 900 '
    set -e
    DEBIAN_FRONTEND=noninteractive; export DEBIAN_FRONTEND
    apt-get -y install lynx sp sgml-data mutt >/dev/null'
}
