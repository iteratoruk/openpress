# Tests of the order in which modules are built.  doc/build.txt, 3.4 to 3.7.
#
# Copyright (C) 2000 Iterator Ltd.  This program is free software; you
# can redistribute it and/or modify it under the terms of the GNU General
# Public License, version 2 or (at your option) any later version.  It
# comes with NO WARRANTY.  See the file COPYING.

import shutil
import string

import ibuild
from trees import tree_of


def test_a_module_is_built_after_what_it_depends_on():
    tree = tree_of({'bind': "depends = ['commons']\n", 'commons': ""})
    try:
        assert ibuild.build_order(tree, ['bind']) == ['commons', 'bind']
    finally:
        shutil.rmtree(tree)


def test_a_module_needed_twice_is_built_once_and_first():
    tree = tree_of({'web': "depends = ['bind', 'commons']\n",
                    'bind': "depends = ['commons']\n",
                    'commons': ""})
    try:
        order = ibuild.build_order(tree, ['web'])
        assert order == ['commons', 'bind', 'web'], order
    finally:
        shutil.rmtree(tree)


def test_modules_that_depend_on_each_other_cannot_be_built():
    tree = tree_of({'chicken': "depends = ['egg']\n",
                    'egg': "depends = ['chicken']\n"})
    try:
        try:
            ibuild.build_order(tree, ['egg'])
        except ibuild.BuildError, error:
            assert string.find(str(error), 'egg -> chicken -> egg') >= 0, \
                   str(error)
        else:
            raise AssertionError, 'a circle of modules was given an order'
    finally:
        shutil.rmtree(tree)


def test_a_dependency_that_is_not_in_the_tree_is_named_with_its_dependant():
    tree = tree_of({'bind': "depends = ['comons']\n", 'commons': ""})
    try:
        try:
            ibuild.build_order(tree, ['bind'])
        except ibuild.BuildError, error:
            assert string.find(str(error), 'comons') >= 0, str(error)
            assert string.find(str(error), 'needed by bind') >= 0, str(error)
        else:
            raise AssertionError, 'a missing module was given an order'
    finally:
        shutil.rmtree(tree)


def test_the_modules_of_a_tree_are_its_directories_with_BUILD_files():
    tree = tree_of({'web': "depends = ['commons']\n", 'commons': "",
                    'notes': None})
    try:
        assert ibuild.all_modules(tree) == ['commons', 'web']
    finally:
        shutil.rmtree(tree)
