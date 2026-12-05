# The first disk is driven by DMA now, and will be after every boot. Run
# as root.
set -e
PATH=/sbin:/usr/sbin:$PATH
test -x /sbin/hdparm
hdparm -d /dev/hda | grep "using_dma *= *1 (on)" >/dev/null
test -x /etc/init.d/disk-dma
ls /etc/rcS.d | grep "^S[0-9][0-9]disk-dma$" >/dev/null
