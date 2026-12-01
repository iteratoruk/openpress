#!/usr/bin/env python3
"""Shut the guest down cleanly, then stop QEMU.

    scripts/stop.sh

Asks the guest to halt, watches the serial console on port 2300 until the
kernel prints "Power down.", and only then tells the QEMU monitor to quit.
The guest's filesystem has no journal, so QEMU is never told to quit on any
other evidence: if the message is not seen within three minutes this exits
with status 1 and leaves QEMU running. Look at the screen with
scripts/guest-screen and decide by hand.

This depends on the guest's kernel writing its messages to the serial line
(console=ttyS0 in /etc/lilo.conf). What the guest prints while shutting down
is copied to standard output.
"""
import os
import socket
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
LAST_WORDS = b"Power down."


def fail(message):
    sys.stderr.write("stop.sh: %s\n" % message)
    sys.exit(1)


def main():
    try:
        socket.create_connection(("127.0.0.1", 2301), timeout=5).close()
    except OSError:
        fail("QEMU is not running (nothing answers on port 2301)")

    # The delay lets guest-run finish and leave the serial line free.
    asked = subprocess.run(
        [os.path.join(HERE, "guest-run"), "--root",
         'nohup sh -c "sleep 5; shutdown -h now" >/dev/null 2>&1 &'])
    if asked.returncode != 0:
        fail("could not ask the guest to shut down; QEMU left running")

    try:
        serial = socket.create_connection(("127.0.0.1", 2300), timeout=10)
    except OSError as e:
        fail("cannot watch the serial console: %s; QEMU left running" % e)
    seen = b""
    deadline = time.time() + 180
    while LAST_WORDS not in seen:
        if time.time() > deadline:
            fail('"Power down." was not seen within three minutes; '
                 "QEMU left running")
        serial.settimeout(5)
        try:
            data = serial.recv(4096)
        except socket.timeout:
            continue
        if not data:
            fail("the serial console closed unexpectedly")
        while b"\xff" in data:                 # telnet option negotiation
            i = data.index(b"\xff")
            data = data[:i] + data[i + 3:]
        sys.stdout.buffer.write(data.replace(b"\r\n", b"\n"))
        sys.stdout.buffer.flush()
        seen = (seen + data)[-4096:]
    serial.close()
    time.sleep(2)       # the message is the kernel's last act; let it settle

    subprocess.run([os.path.join(HERE, "qemu-monitor"), "quit"])
    for attempt in range(20):
        try:
            socket.create_connection(("127.0.0.1", 2301), timeout=2).close()
        except OSError:
            print("QEMU stopped.")
            return
        time.sleep(0.5)
    fail("QEMU did not exit after quit")


if __name__ == "__main__":
    main()
