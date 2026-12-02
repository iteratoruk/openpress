# Trees of modules for the tests to build.
#
# Copyright (C) 2000 Iterator Ltd.  This program is free software; you
# can redistribute it and/or modify it under the terms of the GNU General
# Public License, version 2 or (at your option) any later version.  It
# comes with NO WARRANTY.  See the file COPYING.

import os
import shutil
import tempfile


def tree_of(declarations):
    """Make a tree of modules.  declarations maps each module's name to
    the text of its BUILD file, or to None for a directory without one."""
    tree = tempfile.mktemp()
    os.mkdir(tree)
    for name in declarations.keys():
        os.mkdir(os.path.join(tree, name))
        if declarations[name] is not None:
            open(os.path.join(tree, name, 'BUILD'), 'w').write(declarations[name])
    return tree


def write_files(tree, files):
    """Add files to a tree.  files maps each path, relative to the tree,
    to the text of the file."""
    for path in files.keys():
        full = os.path.join(tree, path)
        if not os.path.isdir(os.path.dirname(full)):
            os.makedirs(os.path.dirname(full))
        open(full, 'w').write(files[path])


def remove(path):
    """Remove a tree or a build area, whether or not it was ever made."""
    if os.path.exists(path):
        shutil.rmtree(path)
