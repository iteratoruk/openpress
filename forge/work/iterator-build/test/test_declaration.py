# Tests of how a module declares itself.  doc/build.txt, section 3.1.
#
# Copyright (C) 2000 Iterator Ltd.  This program is free software; you
# can redistribute it and/or modify it under the terms of the GNU General
# Public License, version 2 or (at your option) any later version.  It
# comes with NO WARRANTY.  See the file COPYING.

import shutil
import string

import ibuild
from trees import tree_of


def test_a_module_names_the_modules_it_depends_on():
    tree = tree_of({'bind': "depends = ['commons']\n"})
    try:
        module = ibuild.read_module(tree, 'bind')
        assert module.name == 'bind'
        assert module.depends == ['commons'], module.depends
    finally:
        shutil.rmtree(tree)


def test_a_module_that_says_nothing_depends_on_nothing():
    tree = tree_of({'commons': "# nothing to declare\n"})
    try:
        assert ibuild.read_module(tree, 'commons').depends == []
    finally:
        shutil.rmtree(tree)


def test_a_directory_without_a_BUILD_file_is_not_a_module():
    tree = tree_of({'notes': None})
    try:
        try:
            ibuild.read_module(tree, 'notes')
        except ibuild.BuildError, error:
            assert string.find(str(error), 'notes') >= 0, str(error)
        else:
            raise AssertionError, 'a directory with no BUILD file was read'
    finally:
        shutil.rmtree(tree)
