describe="Drive the disk by DMA, now and at every boot, with hdparm from potato"

# The kernel leaves an IDE disk in programmed I/O unless told otherwise,
# and the BIOS of this machine says nothing to it. In programmed I/O the
# processor moves every word itself; with DMA the controller does. Setting
# it with hdparm at boot is the usual tuning of a Linux machine of the time.
#
# Here it matters more than it did on real hardware: under KVM every word
# of programmed I/O stops the virtual machine, and a build that takes four
# minutes with DMA was still running after forty without it.

verify() {
  guest_root --via telnet --timeout 120 "$(cat provision/checks/disk-dma.sh)"
}

apply() {
  guest_root --timeout 600 '
    set -e
    PATH=/sbin:/usr/sbin:$PATH
    DEBIAN_FRONTEND=noninteractive; export DEBIAN_FRONTEND
    apt-get -y install hdparm >/dev/null
    cat > /etc/init.d/disk-dma <<"SCRIPT"
#!/bin/sh
# Drive the first IDE disk by DMA (provisioning step 45-disk-dma).
case "$1" in
  start|"")
    /sbin/hdparm -d1 /dev/hda >/dev/null
    ;;
  stop|restart|reload|force-reload)
    ;;
  *)
    echo "Usage: /etc/init.d/disk-dma start" >&2
    exit 1
    ;;
esac
exit 0
SCRIPT
    chmod 755 /etc/init.d/disk-dma
    ls /etc/rcS.d | grep "disk-dma" >/dev/null || update-rc.d disk-dma start 40 S . >/dev/null
    /etc/init.d/disk-dma start'
}
