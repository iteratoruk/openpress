#!/usr/bin/env python3
"""Tests that scripts/guest-run delivers a long command whole through the
serial console. They need a running guest.

    tests/guest-run-upload.test.py

A long command used to arrive short by a hundred bytes or so, depending on
timing: the unchanged helper lost bytes in half its runs once 0.3 s passed
between reaching the shell and sending the command, and in none otherwise
(docs/INSTALL-NOTES.md, 2 December 2026). So that the tests do not depend on
luck, each run here is made with that pause in place: the helper is loaded
as a module and its reach_shell_on_serial is wrapped. Nothing else of it is
touched.
"""
import argparse
import importlib.machinery
import importlib.util
import io
import os
import sys
import time

sys.dont_write_bytecode = True     # the helper is a script, not a module
HERE = os.path.dirname(os.path.abspath(__file__))
loader = importlib.machinery.SourceFileLoader(
    "guest_run", os.path.join(HERE, "..", "scripts", "guest-run"))
spec = importlib.util.spec_from_loader("guest_run", loader)
guest_run = importlib.util.module_from_spec(spec)
loader.exec_module(guest_run)

reach = guest_run.reach_shell_on_serial


def reach_then_pause(line):
    found = reach(line)
    time.sleep(0.3)
    return found


guest_run.reach_shell_on_serial = reach_then_pause


class Captured:
    def __init__(self):
        self.buffer = io.BytesIO()


def run(command):
    """(status, output) of one run through the serial console; the status
    is the text of the helper's failure if it failed."""
    args = argparse.Namespace(command=command, root=False, timeout=300, via="serial")
    real, sys.stdout = sys.stdout, Captured()
    try:
        status = guest_run.run(args)
    except guest_run.HelperFailure as e:
        status = str(e)
    finally:
        captured, sys.stdout = sys.stdout, real
    return status, captured.buffer.getvalue()


passed = failed = 0


def case(name, problems):
    global passed, failed
    if problems:
        failed += 1
        print("FAIL  " + name)
        for p in problems[:4]:
            print("      " + p)
    else:
        passed += 1
        print("ok    " + name)
    sys.stdout.flush()


def many_short_lines(lines):
    return "".join("v%d=%d # padding padding padding padding padding\n" % (i, i)
                   for i in range(1, lines + 1)) + "echo $v%d\n" % lines


problems = []
for attempt in range(1, 11):
    status, out = run(many_short_lines(400))
    if (status, out) != (0, b"400\n"):
        problems.append("run %d: status %r, output %r" % (attempt, status, out[:60]))
case("a 20 KB command arrives whole, ten times running", problems)

status, out = run(many_short_lines(2400))
case("a 130 KB command arrives whole",
     [] if (status, out) == (0, b"2400\n") else ["status %r, output %r" % (status, out[:60])])

long_line = "echo " + "x" * 3990
problems = []
for attempt in range(1, 4):
    status, out = run("echo before\n" + long_line + "\necho after\n")
    if (status, out) != (0, b"before\n" + b"x" * 3990 + b"\nafter\n"):
        problems.append("run %d: status %r, %d bytes of output" % (attempt, status, len(out)))
case("lines of nearly 4000 bytes arrive whole", problems)

status, out = run("printf 'no newline at the end'")
case("a short command still works",
     [] if (status, out) == (0, b"no newline at the end") else ["status %r, output %r" % (status, out)])

print()
print("%d passed, %d failed" % (passed, failed))
sys.exit(1 if failed else 0)
