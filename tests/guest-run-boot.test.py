#!/usr/bin/env python3
"""Tests of how scripts/guest-run waits for the serial console.

    tests/guest-run-boot.test.py

They need no guest: each case plays the guest's side of the serial line from
a script, on a port of its own, and states what the helper may and may not
type at it. The danger they guard against is real: a boot that is checking
the disk prints no prompt for a minute, and an interrupt typed at it then
kills the check and leaves the root filesystem read-only
(docs/INSTALL-NOTES.md, 2 December 2026).
"""
import importlib.machinery
import importlib.util
import os
import socket
import sys
import threading
import time

sys.dont_write_bytecode = True     # the helper is a script, not a module
HERE = os.path.dirname(os.path.abspath(__file__))
loader = importlib.machinery.SourceFileLoader(
    "guest_run", os.path.join(HERE, "..", "scripts", "guest-run"))
spec = importlib.util.spec_from_loader("guest_run", loader)
guest_run = importlib.util.module_from_spec(spec)
loader.exec_module(guest_run)

INTERRUPT, END_OF_INPUT = b"\x03", b"\x04"
PROMPT = b"\r\nmiles@openpress:~$ "


class FakeConsole:
    """The guest's end of the serial line.

    says: a list of (seconds to wait first, bytes to send), sent in order as
          soon as a caller connects, as a booting machine would.
    on_interrupt: bytes sent each time an interrupt arrives.
    after_interrupt: what on_newline becomes once an interrupt has arrived
          (the program that held the terminal is gone); None for no change.
    on_newline: bytes sent each time a newline arrives; a terminal that
          echoes sends CR LF, a shell follows it with its prompt.
    """

    def __init__(self, says=(), on_interrupt=b"", on_newline=b"\r\n",
                 after_interrupt=None):
        self.says, self.on_interrupt, self.on_newline = says, on_interrupt, on_newline
        self.after_interrupt = after_interrupt
        self.typed = []                 # (seconds since connection, byte)
        self.server = socket.socket()
        self.server.bind(("127.0.0.1", 0))
        self.server.listen(1)
        self.port = self.server.getsockname()[1]
        threading.Thread(target=self._serve, daemon=True).start()

    def _serve(self):
        conn, _ = self.server.accept()
        self.began = time.time()
        threading.Thread(target=self._talk, args=(conn,), daemon=True).start()
        while True:
            try:
                data = conn.recv(4096)
            except OSError:
                return
            if not data:
                return
            for c in data:
                c = bytes((c,))
                self.typed.append((time.time() - self.began, c))
                try:
                    if c == INTERRUPT:
                        conn.sendall(self.on_interrupt)
                        if self.after_interrupt is not None:
                            self.on_newline = self.after_interrupt
                    elif c == b"\n":
                        conn.sendall(self.on_newline)
                except OSError:
                    return

    def _talk(self, conn):
        for wait, text in self.says:
            time.sleep(wait)
            try:
                conn.sendall(text)
            except OSError:
                return

    def typed_bytes(self):
        return b"".join(c for _, c in self.typed)

    def first(self, byte):
        for when, c in self.typed:
            if c == byte:
                return when
        return None


passed = failed = 0


def case(name, problems):
    global passed, failed
    if problems:
        failed += 1
        print("FAIL  " + name)
        for p in problems:
            print("      " + p)
    else:
        passed += 1
        print("ok    " + name)


def reach(console):
    """What reach_shell_on_serial returns, and how long it took."""
    line = guest_run.Line(console.port)
    began = time.time()
    try:
        result = guest_run.reach_shell_on_serial(line)
    except guest_run.HelperFailure as e:
        result = e
    took = time.time() - began
    line.sock.close()
    return result, took


def a_boot_that_goes_quiet_is_left_alone():
    # Boot messages, then eight seconds in which the disk check says
    # nothing, then the rest of the boot and the login prompt.
    console = FakeConsole(says=[
        (0.2, b"Checking root file system...\r\n"),
        (0.5, b"/dev/hda1 has reached maximal mount count, check forced.\r\n"),
        (8.0, b"/dev/hda1: |====                    | 12.0%   \x08\x08\x08"),
        (1.0, b"\r\n/dev/hda1: 14277/732960 files, 65857/1463915 blocks\r\n"),
        (1.0, b"INIT: Entering runlevel: 2\r\n"),
        (1.0, b"\r\nDebian GNU/Linux 2.2 openpress ttyS0\r\n\r\nopenpress login: "),
    ])
    result, took = reach(console)
    problems = []
    typed = console.typed_bytes()
    if INTERRUPT in typed or END_OF_INPUT in typed:
        problems.append("an interrupt or end of input was typed %.1f s into the boot"
                        % min(t for t in (console.first(INTERRUPT),
                                          console.first(END_OF_INPUT)) if t is not None))
    if result is not False:
        problems.append("wanted False (a login prompt), got %r" % (result,))
    case("a boot that goes quiet for a while is not interrupted", problems)


def a_program_holding_the_terminal_is_interrupted_after_a_long_silence():
    # Something left running reads the terminal and says nothing; an
    # interrupt ends it and the shell prompts again.
    guest_run.SILENCE_BEFORE_INTERRUPT = 4
    console = FakeConsole(on_interrupt=b"^C" + PROMPT, after_interrupt=PROMPT)
    result, took = reach(console)
    guest_run.SILENCE_BEFORE_INTERRUPT = DEFAULT_SILENCE
    problems = []
    when = console.first(INTERRUPT)
    if when is None:
        problems.append("no interrupt was typed")
    elif when < 4:
        problems.append("the interrupt came after %.1f s of silence, before the 4 s allowed" % when)
    if result is not True:
        problems.append("wanted True (a shell prompt), got %r" % (result,))
    case("a silent program holding the terminal is interrupted, but not at once", problems)


def an_idle_shell_is_found_at_once():
    console = FakeConsole(on_newline=PROMPT)
    result, took = reach(console)
    problems = []
    if result is not True:
        problems.append("wanted True (a shell prompt), got %r" % (result,))
    if took > 2:
        problems.append("took %.1f s" % took)
    if INTERRUPT in console.typed_bytes():
        problems.append("an interrupt was typed")
    case("a shell waiting at its prompt is found at once", problems)


def a_line_that_never_answers_is_given_up():
    guest_run.SILENCE_BEFORE_INTERRUPT = 1
    console = FakeConsole(on_newline=b"")
    result, took = reach(console)
    guest_run.SILENCE_BEFORE_INTERRUPT = DEFAULT_SILENCE
    problems = []
    if not isinstance(result, guest_run.HelperFailure):
        problems.append("wanted a HelperFailure, got %r" % (result,))
    elif "neither a login prompt nor a shell prompt" not in str(result):
        problems.append("the failure says: %s" % result)
    if took > 15:
        problems.append("took %.1f s to give up" % took)
    case("a line that never answers is given up with a reason", problems)


DEFAULT_SILENCE = getattr(guest_run, "SILENCE_BEFORE_INTERRUPT", None)
case("the silence allowed before an interrupt is at least 30 s",
     [] if DEFAULT_SILENCE is not None and DEFAULT_SILENCE >= 30
     else ["SILENCE_BEFORE_INTERRUPT is %r" % (DEFAULT_SILENCE,)])
a_boot_that_goes_quiet_is_left_alone()
a_program_holding_the_terminal_is_interrupted_after_a_long_silence()
an_idle_shell_is_found_at_once()
a_line_that_never_answers_is_given_up()

print()
print("%d passed, %d failed" % (passed, failed))
sys.exit(1 if failed else 0)
