# Tests of making a web application.  doc/build.txt, 3.13 and 3.14.
# They run the real compiler and are slow.
#
# Copyright (C) 2000 Iterator Ltd.  This program is free software; you
# can redistribute it and/or modify it under the terms of the GNU General
# Public License, version 2 or (at your option) any later version.  It
# comes with NO WARRANTY.  See the file COPYING.

import os
import shutil
import string
import tempfile

import ibuild
from trees import remove, tree_of, write_files
from test_java import GREETING, SHOUT, Quiet, jar_of_greeting

WEB_XML = '<web-app></web-app>\n'


def site(made, declaration):
    """A tree in which the module site is a web application that
    depends on the module one."""
    tree = tree_of({'one': "", 'site': "depends = ['one']\n" + declaration})
    write_files(tree, {
        'one/src/one/Greeting.java': GREETING,
        'one/src/one/greetings.sql': '-- name: all\n',
        'site/src/two/Shout.java': SHOUT,
        'site/web/WEB-INF/web.xml': WEB_XML,
        'site/web/WEB-INF/CVS/Entries': 'D\n',
        'site/web/images/logo.gif': 'GIF89a',
        'site/web/CVS/Entries': 'D\n'})
    return tree


def test_a_web_application_is_made_of_a_module_that_declares_one():
    made, jar = jar_of_greeting()
    engine = os.path.join(made, 'engine.jar')
    shutil.copy(jar, engine)
    tree = site(made, "webapp = 'web'\njars = ['%s']\nengine_jars = ['%s']\n"
                      % (jar, engine))
    area = tempfile.mktemp()
    try:
        ibuild.build(tree, area, ['site'], Quiet())
        webapp = os.path.join(area, 'site', 'webapp')
        inf = os.path.join(webapp, 'WEB-INF')
        # its own files
        assert open(os.path.join(inf, 'web.xml')).read() == WEB_XML
        assert os.path.isfile(os.path.join(webapp, 'images', 'logo.gif'))
        assert not os.path.exists(os.path.join(webapp, 'CVS'))
        assert not os.path.exists(os.path.join(inf, 'CVS'))
        # its classes and those of what it depends on
        classes = os.path.join(inf, 'classes')
        assert os.path.isfile(os.path.join(classes, 'two', 'Shout.class'))
        assert os.path.isfile(os.path.join(classes, 'one', 'Greeting.class'))
        assert os.path.isfile(os.path.join(classes, 'one', 'greetings.sql'))
        # the jars, but not the engine's
        assert os.listdir(os.path.join(inf, 'lib')) == ['greeting.jar']
        # and nothing for a module that declares none
        assert not os.path.exists(os.path.join(area, 'one', 'webapp'))
    finally:
        remove(tree)
        remove(area)
        remove(made)


def test_an_engine_jar_is_on_the_class_path_of_what_depends_on_it():
    made, jar = jar_of_greeting()
    tree = tree_of({'uses': "engine_jars = ['%s']\n" % jar,
                    'site': "depends = ['uses']\nwebapp = 'web'\n"})
    write_files(tree, {
        'uses/src/uses/Echo.java': """package uses;
public class Echo {
    public static String text() { return one.Greeting.text(); }
}
""",
        'site/src/two/Shout.java': SHOUT,
        'site/web/WEB-INF/web.xml': WEB_XML})
    area = tempfile.mktemp()
    try:
        ibuild.build(tree, area, ['site'], Quiet())
        inf = os.path.join(area, 'site', 'webapp', 'WEB-INF')
        assert os.path.isfile(os.path.join(inf, 'classes', 'uses',
                                           'Echo.class'))
        assert not os.path.exists(os.path.join(inf, 'lib', 'greeting.jar'))
    finally:
        remove(tree)
        remove(area)
        remove(made)


def test_a_web_application_made_before_is_made_afresh():
    made, jar = jar_of_greeting()
    tree = site(made, "webapp = 'web'\n")
    area = tempfile.mktemp()
    try:
        ibuild.build(tree, area, ['site'], Quiet())
        os.remove(os.path.join(tree, 'site', 'web', 'images', 'logo.gif'))
        ibuild.build(tree, area, ['site'], Quiet())
        assert not os.path.exists(os.path.join(area, 'site', 'webapp',
                                               'images', 'logo.gif'))
    finally:
        remove(tree)
        remove(area)
        remove(made)


def test_a_web_application_needs_its_directory_and_its_web_xml():
    made, jar = jar_of_greeting()
    tree = site(made, "webapp = 'pages'\n")
    area = tempfile.mktemp()
    try:
        try:
            ibuild.build(tree, area, ['site'], Quiet())
            raise AssertionError, 'the build went on'
        except ibuild.BuildError, error:
            assert string.find(str(error), 'site') >= 0, str(error)
            assert string.find(str(error), 'pages/WEB-INF/web.xml') >= 0, \
                   str(error)
    finally:
        remove(tree)
        remove(area)
        remove(made)
