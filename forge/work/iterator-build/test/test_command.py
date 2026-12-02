# Tests of the build command.  doc/build.txt, 3.9 and 3.10.
#
# Copyright (C) 2000 Iterator Ltd.  This program is free software; you
# can redistribute it and/or modify it under the terms of the GNU General
# Public License, version 2 or (at your option) any later version.  It
# comes with NO WARRANTY.  See the file COPYING.

import os
import string
import tempfile

import ibuild
from test_java import two_modules
from trees import remove


class Kept:
    """Keeps what the build writes, to be looked at afterwards."""
    def __init__(self):
        self.text = ''
    def write(self, text):
        self.text = self.text + text


def test_the_command_builds_what_it_is_told_to_and_reports_success():
    tree = two_modules('hello')
    area = tempfile.mktemp()
    log = Kept()
    try:
        status = ibuild.main(['one'], tree, area, log)
        assert status == 0, log.text
        assert os.path.isdir(os.path.join(area, 'one'))
        assert not os.path.exists(os.path.join(area, 'two'))
        assert string.find(log.text, 'built one') >= 0, log.text
    finally:
        remove(tree)
        remove(area)


def test_the_command_reports_failure_and_says_why():
    tree = two_modules('goodbye')
    area = tempfile.mktemp()
    log = Kept()
    try:
        status = ibuild.main(['two'], tree, area, log)
        assert status == 1, log.text
        assert string.find(log.text, 'BUILD FAILED') >= 0, log.text
        assert string.find(log.text, 'one: tests failed') >= 0, log.text
    finally:
        remove(tree)
        remove(area)


def test_the_command_told_nothing_builds_every_module_in_the_tree():
    tree = two_modules('hello')
    area = tempfile.mktemp()
    log = Kept()
    try:
        status = ibuild.main([], tree, area, log)
        assert status == 0, log.text
        assert os.path.isdir(os.path.join(area, 'one'))
        assert os.path.isdir(os.path.join(area, 'two'))
    finally:
        remove(tree)
        remove(area)
