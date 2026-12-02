#! /usr/bin/env python
#
# Build iterator-commons and run its tests.
#
#     python build.py
#
# Classes go to ~/build/iterator-commons/classes, never into the source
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
CLASSES = os.path.join(os.environ['HOME'], 'build', 'iterator-commons', 'classes')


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
    run('javac -d %s -classpath %s:%s %s'
        % (CLASSES, CLASSES, JUNIT, string.join(files)))

    failed = 0
    for path in sources(test):
        if path[-9:] != 'Test.java':
            continue
        name = class_name(test, path)
        output = os.popen('java -classpath %s:%s junit.textui.TestRunner %s 2>&1'
                          % (CLASSES, JUNIT, name)).read()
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
