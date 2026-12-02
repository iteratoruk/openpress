# Tests of building modules written in Java.  doc/build.txt, 3.2, 3.3
# and 3.8.  They run the real compiler and are slow.
#
# Copyright (C) 2000 Iterator Ltd.  This program is free software; you
# can redistribute it and/or modify it under the terms of the GNU General
# Public License, version 2 or (at your option) any later version.  It
# comes with NO WARRANTY.  See the file COPYING.

import os
import string
import tempfile

import ibuild
from trees import remove, tree_of, write_files

GREETING = """package one;
public class Greeting {
    public static String text() { return "hello"; }
}
"""

GREETING_TEST = """package one;
import junit.framework.TestCase;
public class GreetingTest extends TestCase {
    public GreetingTest(String name) { super(name); }
    public void testText() { assertEquals("%s", Greeting.text()); }
}
"""

SHOUT = """package two;
public class Shout {
    public static String text() { return one.Greeting.text() + "!"; }
}
"""


class Quiet:
    """Somewhere for the build to write what nobody will read."""
    def write(self, text):
        pass


def two_modules(expected_greeting):
    tree = tree_of({'one': "", 'two': "depends = ['one']\n"})
    write_files(tree, {
        'one/src/one/Greeting.java': GREETING,
        'one/test/one/GreetingTest.java': GREETING_TEST % expected_greeting,
        'two/src/two/Shout.java': SHOUT})
    return tree


def test_a_module_is_compiled_into_the_build_area():
    tree = two_modules('hello')
    area = tempfile.mktemp()
    try:
        ibuild.build(tree, area, ['one'], Quiet())
        classes = os.path.join(area, 'one', 'classes', 'one')
        assert os.path.isfile(os.path.join(classes, 'Greeting.class'))
        assert os.path.isfile(os.path.join(classes, 'GreetingTest.class'))
        assert not os.path.exists(os.path.join(area, 'two'))
    finally:
        remove(tree)
        remove(area)


def test_a_module_is_compiled_against_what_it_depends_on():
    tree = two_modules('hello')
    area = tempfile.mktemp()
    try:
        ibuild.build(tree, area, ['two'], Quiet())
        assert os.path.isfile(os.path.join(area, 'one', 'classes', 'one',
                                           'Greeting.class'))
        assert os.path.isfile(os.path.join(area, 'two', 'classes', 'two',
                                           'Shout.class'))
    finally:
        remove(tree)
        remove(area)


def test_a_failing_test_stops_the_build_before_the_modules_that_follow():
    tree = two_modules('goodbye')
    area = tempfile.mktemp()
    try:
        try:
            ibuild.build(tree, area, ['two'], Quiet())
        except ibuild.BuildError, error:
            assert string.find(str(error), 'one') >= 0, str(error)
            assert string.find(str(error), 'one.GreetingTest') >= 0, str(error)
        else:
            raise AssertionError, 'the build went on past a failing test'
        assert not os.path.exists(os.path.join(area, 'two'))
    finally:
        remove(tree)
        remove(area)


def test_a_module_that_does_not_compile_stops_the_build():
    tree = two_modules('hello')
    write_files(tree, {'one/src/one/Broken.java': "package one; class {"})
    area = tempfile.mktemp()
    try:
        try:
            ibuild.build(tree, area, ['two'], Quiet())
        except ibuild.BuildError, error:
            assert string.find(str(error), 'one') >= 0, str(error)
            assert string.find(str(error), 'compile') >= 0, str(error)
        else:
            raise AssertionError, 'the build went on past a compiler error'
        assert not os.path.exists(os.path.join(area, 'two'))
    finally:
        remove(tree)
        remove(area)
