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


USES = """package uses;
public class Echo {
    public static String text() { return one.Greeting.text(); }
}
"""

ECHO_TEST = """package four;
import junit.framework.TestCase;
public class EchoTest extends TestCase {
    public EchoTest(String name) { super(name); }
    public void testText() { assertEquals("hello", uses.Echo.text()); }
}
"""


def test_files_that_are_not_java_are_copied_beside_the_classes():
    tree = two_modules('hello')
    write_files(tree, {
        'one/src/one/greetings.sql': '-- name: all\n',
        'one/test/one/expected.txt': 'hello\n',
        'one/src/one/CVS/Entries': 'D\n',
        'one/src/CVS/Root': 'x\n'})
    area = tempfile.mktemp()
    try:
        ibuild.build(tree, area, ['one'], Quiet())
        classes = os.path.join(area, 'one', 'classes')
        copied = os.path.join(classes, 'one', 'greetings.sql')
        assert os.path.isfile(copied)
        assert open(copied).read() == '-- name: all\n'
        assert os.path.isfile(os.path.join(classes, 'one', 'expected.txt'))
        assert not os.path.exists(os.path.join(classes, 'one', 'CVS'))
        assert not os.path.exists(os.path.join(classes, 'CVS'))
        assert not os.path.exists(os.path.join(classes, 'one',
                                               'Greeting.java'))
    finally:
        remove(tree)
        remove(area)


def jar_of_greeting():
    """A jar, outside any tree, that holds the class one.Greeting."""
    made = tempfile.mktemp()
    write_files(made, {'one/Greeting.java': GREETING})
    command = ('cd %s && javac one/Greeting.java && jar cf greeting.jar '
               'one/Greeting.class' % made)
    assert os.system(command) == 0
    return made, os.path.join(made, 'greeting.jar')


def test_a_module_may_name_jars_from_outside_the_tree():
    made, jar = jar_of_greeting()
    tree = tree_of({'uses': "jars = ['%s']\n" % jar,
                    'four': "depends = ['uses']\n"})
    write_files(tree, {'uses/src/uses/Echo.java': USES,
                       'four/test/four/EchoTest.java': ECHO_TEST})
    area = tempfile.mktemp()
    try:
        ibuild.build(tree, area, ['four'], Quiet())
        assert os.path.isfile(os.path.join(area, 'uses', 'classes', 'uses',
                                           'Echo.class'))
    finally:
        remove(tree)
        remove(area)
        remove(made)


def test_a_jar_that_is_not_there_stops_the_build():
    tree = tree_of({'uses': "jars = ['/nowhere/greeting.jar']\n"})
    write_files(tree, {'uses/src/uses/Echo.java': USES})
    area = tempfile.mktemp()
    try:
        try:
            ibuild.build(tree, area, ['uses'], Quiet())
            raise AssertionError, 'the build went on'
        except ibuild.BuildError, error:
            assert string.find(str(error), '/nowhere/greeting.jar') >= 0
            assert string.find(str(error), 'uses') >= 0
    finally:
        remove(tree)
        remove(area)


WHERE_TEST = """package one;
import java.io.File;
import junit.framework.TestCase;
public class WhereTest extends TestCase {
    public WhereTest(String name) { super(name); }
    public void testWhere() {
        File module = new File(System.getProperty("module.directory"));
        assert(new File(module, "pages/hello.html").isFile());
    }
}
"""


def test_a_test_is_told_where_its_module_is():
    tree = tree_of({'one': ""})
    write_files(tree, {'one/test/one/WhereTest.java': WHERE_TEST,
                       'one/pages/hello.html': '<p>hello</p>\n'})
    area = tempfile.mktemp()
    try:
        ibuild.build(tree, area, ['one'], Quiet())
    finally:
        remove(tree)
        remove(area)


ROOMY_TEST = """package one;
import junit.framework.TestCase;
public class RoomyTest extends TestCase {
    private byte[][] kept = new byte[80][];
    public RoomyTest(String name) { super(name); }
    public void testEightyMegabytesAreKept() {
        for (int i = 0; i < kept.length; i++) {
            kept[i] = new byte[1024 * 1024];
        }
    }
}
"""


def test_a_test_class_has_room_for_what_junit_keeps():
    # 3.3: more than the 64 megabytes a Java machine takes unasked.
    tree = tree_of({'one': ""})
    write_files(tree, {'one/test/one/RoomyTest.java': ROOMY_TEST})
    area = tempfile.mktemp()
    try:
        ibuild.build(tree, area, ['one'], Quiet())
    finally:
        remove(tree)
        remove(area)
