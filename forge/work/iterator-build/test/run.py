#! /usr/bin/env python
#
# Run the tests of iterator-build.
#
#     python test/run.py
#
# A test is a function whose name begins with "test_", in a file here
# whose name begins with "test_".  It fails by raising an exception,
# most simply with an assert statement.  The exit status is 0 only if
# every test passed.
#
# Copyright (C) 2000 Iterator Ltd.  This program is free software; you
# can redistribute it and/or modify it under the terms of the GNU General
# Public License, version 2 or (at your option) any later version.  It
# comes with NO WARRANTY.  See the file COPYING.

import glob
import os
import sys
import traceback

HERE = os.path.dirname(os.path.abspath(sys.argv[0]))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.dirname(HERE))


def main():
    ran = 0
    failed = 0
    files = glob.glob(os.path.join(HERE, 'test_*.py'))
    files.sort()
    for path in files:
        name = os.path.basename(path)[:-3]
        module = __import__(name)
        for attribute in dir(module):
            if attribute[:5] != 'test_':
                continue
            ran = ran + 1
            try:
                getattr(module, attribute)()
            except:
                failed = failed + 1
                print 'FAILED %s.%s' % (name, attribute)
                traceback.print_exc(file=sys.stdout)
    print '%d tests, %d failed' % (ran, failed)
    if failed:
        sys.exit(1)


main()
