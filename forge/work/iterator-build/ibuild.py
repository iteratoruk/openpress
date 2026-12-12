# The Iterator build.  doc/build.txt says what it is required to do.
#
# Copyright (C) 2000 Iterator Ltd.  This program is free software; you
# can redistribute it and/or modify it under the terms of the GNU General
# Public License, version 2 or (at your option) any later version.  It
# comes with NO WARRANTY.  See the file COPYING.

import os
import shutil
import string

JUNIT = '/usr/local/junit2/junit.jar'


class BuildError(Exception):
    """The build cannot go on.  The message says why."""


class Module:
    """One module of the tree, as it declares itself in its BUILD file."""

    def __init__(self, name, depends, jars=[], engine_jars=[], webapp=None):
        self.name = name
        self.depends = depends
        self.jars = jars
        self.engine_jars = engine_jars
        self.webapp = webapp


def read_module(tree, name):
    """The module of that name in the tree."""
    declaration = os.path.join(tree, name, 'BUILD')
    if not os.path.isfile(declaration):
        raise BuildError, '%s is not a module: it has no BUILD file' % name
    declared = {}
    execfile(declaration, declared)
    return Module(name, declared.get('depends', []), declared.get('jars', []),
                  declared.get('engine_jars', []), declared.get('webapp'))


def build_order(tree, names):
    """The modules that must be built for the named ones to be built,
    in an order in which they can be."""
    order = []
    for name in names:
        _place(tree, name, order, [])
    return order


def _place(tree, name, order, wanted_by):
    """Put a module into the order, after everything it depends on.
    wanted_by is the chain of modules that led here, outermost first."""
    if name in order:
        return
    if name in wanted_by:
        circle = wanted_by[wanted_by.index(name):] + [name]
        raise BuildError, ('modules depend on each other: '
                           + string.join(circle, ' -> '))
    try:
        module = read_module(tree, name)
    except BuildError, error:
        if wanted_by:
            raise BuildError, '%s (needed by %s)' % (error, wanted_by[-1])
        raise
    for needed in module.depends:
        _place(tree, needed, order, wanted_by + [name])
    order.append(name)


def all_modules(tree):
    """The names of every module in the tree, in alphabetical order."""
    names = []
    for name in os.listdir(tree):
        if os.path.isfile(os.path.join(tree, name, 'BUILD')):
            names.append(name)
    names.sort()
    return names


def build(tree, area, names, log):
    """Build the named modules, and first whatever they depend on.
    Classes go under the build area, never into the tree."""
    for name in build_order(tree, names):
        log.write('building %s\n' % name)
        _build_java(tree, area, name, log)
        if read_module(tree, name).webapp:
            _build_webapp(tree, area, name)


def _classes(area, name):
    return os.path.join(area, name, 'classes')


def _sources(directory):
    """Every .java file under a directory, which need not exist."""
    found = []
    def visit(found, directory, names):
        for name in names:
            if name[-5:] == '.java':
                found.append(os.path.join(directory, name))
    os.path.walk(directory, visit, found)
    found.sort()
    return found


def _copy_others(directory, classes):
    """Copy every file under a directory that is not Java source to
    the same place under the classes, so that a program finds it on
    its class path.  What CVS keeps there is left behind."""
    _copy(directory, classes, '.java')


def _copy(directory, to, but_not=None):
    """Copy the files under one directory, which need not exist, to
    the same places under another, except CVS's own and those whose
    names end with but_not."""
    def visit(to, here, names, directory=directory, but_not=but_not):
        if 'CVS' in names:
            names.remove('CVS')
        for name in names:
            path = os.path.join(here, name)
            if but_not and name[-len(but_not):] == but_not:
                continue
            if os.path.isfile(path):
                beside = to + here[len(directory):]
                if not os.path.isdir(beside):
                    os.makedirs(beside)
                shutil.copy(path, beside)
    os.path.walk(directory, visit, to)


def _build_webapp(tree, area, name):
    """Make the module's web application in the build area: its own
    web directory, the classes of the module and of all it depends
    on, and their jars other than those the servlet engine has."""
    own = os.path.join(tree, name, read_module(tree, name).webapp)
    if not os.path.isfile(os.path.join(own, 'WEB-INF', 'web.xml')):
        raise BuildError, ('%s: there is no %s/WEB-INF/web.xml to make a '
                           'web application of'
                           % (name, read_module(tree, name).webapp))
    webapp = os.path.join(area, name, 'webapp')
    if os.path.isdir(webapp):
        shutil.rmtree(webapp)
    os.makedirs(webapp)
    _copy(own, webapp)
    lib = os.path.join(webapp, 'WEB-INF', 'lib')
    for needed in build_order(tree, [name]):
        _copy(_classes(area, needed), os.path.join(webapp, 'WEB-INF',
                                                    'classes'))
        for jar in read_module(tree, needed).jars:
            if not os.path.isdir(lib):
                os.makedirs(lib)
            shutil.copy(jar, lib)


def _build_java(tree, area, name, log):
    classes = _classes(area, name)
    if os.path.isdir(classes):
        shutil.rmtree(classes)
    os.makedirs(classes)
    _copy_others(os.path.join(tree, name, 'src'), classes)
    _copy_others(os.path.join(tree, name, 'test'), classes)
    files = (_sources(os.path.join(tree, name, 'src'))
             + _sources(os.path.join(tree, name, 'test')))
    classpath = [classes, JUNIT]
    for needed in build_order(tree, [name]):
        if needed != name:
            classpath.append(_classes(area, needed))
        module = read_module(tree, needed)
        for jar in module.jars + module.engine_jars:
            if not os.path.isfile(jar):
                raise BuildError, ('%s: %s needs %s, which is not there'
                                   % (name, needed, jar))
            classpath.append(jar)
    classpath = string.join(classpath, ':')
    output, succeeded = _run('javac -d %s -classpath %s %s'
                             % (classes, classpath, string.join(files)), log)
    if not succeeded:
        raise BuildError, '%s: did not compile' % name
    test = os.path.join(tree, name, 'test')
    for path in _sources(test):
        if path[-9:] != 'Test.java':
            continue
        test_class = string.join(string.split(path[len(test) + 1:-5], os.sep),
                                 '.')
        # JUnit keeps every test of a class, with whatever its setUp
        # made, until the class has been run: doc/build.txt, 3.3.
        output, succeeded = _run('java -Xmx128m -classpath %s '
                                 '-Dmodule.directory=%s '
                                 'junit.textui.TestRunner %s'
                                 % (classpath, os.path.join(tree, name),
                                    test_class), log)
        if not _passed(output):
            raise BuildError, '%s: tests failed in %s' % (name, test_class)


def _passed(output):
    """Whether JUnit's text runner reported success.  It exits with
    status 0 whatever happened, so what it printed is all there is."""
    # pn: a test runner that exits 0 when tests fail.  It is JUnit's,
    # not ours.  We go by "OK" and nothing else.
    for line in string.split(output, '\n'):
        if line[:2] == 'OK':
            return 1
    return 0


def _run(command, log):
    """Run a command, logging what it prints.  Returns that and whether
    the command succeeded."""
    log.write(command + '\n')
    pipe = os.popen(command + ' 2>&1')
    output = pipe.read()
    status = pipe.close()
    log.write(output)
    return output, status is None


def main(names, tree, area, log):
    """The build command.  Returns its exit status."""
    try:
        if not names:
            names = all_modules(tree)
        build(tree, area, names, log)
    except BuildError, error:
        log.write('BUILD FAILED: %s\n' % error)
        return 1
    for name in build_order(tree, names):
        log.write('built %s\n' % name)
    return 0
