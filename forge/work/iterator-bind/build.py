#! /usr/bin/env python
#
# Build iterator-bind and run its tests.
#
#     python build.py
#
# Classes go to ~/build/iterator-bind/classes, never into the source
# tree.  Every class under test/ whose name ends in "Test" is run with
# JUnit's text runner.  That runner exits with status 0 whatever happens,
# so its output is read: a run has passed only if it printed "OK".
#
# This is a stopgap until iterator-build exists.
#
# Copyright (C) 2000 Iterator Ltd.  This program is free software; you
# can redistribute it and/or modify it under the terms of the GNU General
# Public License, version 2 or (at your option) any later version.  It
# comes with NO WARRANTY.  See the file COPYING.

import os
import string
import sys

JUNIT = '/usr/local/junit2/junit.jar'
HERE = os.path.dirname(os.path.abspath(sys.argv[0]))
BUILD = os.path.join(os.environ['HOME'], 'build')
CLASSES = os.path.join(BUILD, 'iterator-bind', 'classes')

# Modules whose classes this one is compiled against.  Each must have
# been built already.
DEPENDS = ['iterator-commons']


def sources(top):
    """Every .java file under top, as a list of paths."""
    found = []
    def visit(found, directory, names):
        for name in names:
            if name[-5:] == '.java':
                found.append(os.path.join(directory, name))
    os.path.walk(top, visit, found)
    found.sort()
    return found


def class_name(top, path):
    """test/com/iterator/Foo.java under test -> com.iterator.Foo"""
    relative = path[len(top) + 1:-5]
    return string.join(string.split(relative, os.sep), '.')


def run(command):
    print command
    sys.stdout.flush()
    if os.system(command) != 0:
        print 'build.py: FAILED'
        sys.exit(1)


def main():
    src = os.path.join(HERE, 'src')
    test = os.path.join(HERE, 'test')
    run('rm -rf %s && mkdir -p %s' % (CLASSES, CLASSES))
    files = sources(src) + sources(test)
    classpath = [CLASSES, JUNIT]
    for module in DEPENDS:
        classpath.append(os.path.join(BUILD, module, 'classes'))
    classpath = string.join(classpath, ':')
    run('javac -d %s -classpath %s %s'
        % (CLASSES, classpath, string.join(files)))

    failed = 0
    for path in sources(test):
        if path[-9:] != 'Test.java':
            continue
        name = class_name(test, path)
        output = os.popen('java -classpath %s junit.textui.TestRunner %s 2>&1'
                          % (classpath, name)).read()
        print name
        print output
        passed = 0
        for line in string.split(output, '\n'):
            if line[:2] == 'OK':
                passed = 1
        if not passed:
            failed = 1
    if failed:
        print 'build.py: TESTS FAILED'
        sys.exit(1)
    print 'build.py: all tests passed'


main()
