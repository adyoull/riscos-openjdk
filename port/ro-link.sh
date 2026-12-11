#!/bin/bash
# Copyright (c) 2026, Andrew Youll. All rights reserved.
# DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
#
# This code is free software; you can redistribute it and/or modify it
# under the terms of the GNU General Public License version 2 only, as
# published by the Free Software Foundation.  Oracle designates this
# particular file as subject to the "Classpath" exception as provided
# by Oracle in the LICENSE file that accompanied this code.
#
# This code is distributed in the hope that it will be useful, but WITHOUT
# ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
# FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
# version 2 for more details (a copy is included in the LICENSE file that
# accompanied this code).
#
# You should have received a copy of the GNU General Public License version
# 2 along with this work; if not, write to the Free Software Foundation,
# Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
#
# Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
# or visit www.oracle.com if you need additional information or have any
# questions.

# ro-link.sh: link the static RISC OS java with its symbol table.
# Run after `make static-launcher-only` (which links java once without it).
set -e
J=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk; P=$J/port; L=$J/src/build/riscos/support/static-native/launcher
T=/opt/rtc/tc/bin/arm-riscos-gnueabihf
LIBS=$(tr ' ' '\n' < $L/BUILD_LAUNCHER_java_run_ld.cmdline | grep '\.a$')
# With java.desktop (libawt): fontconfig, linked in and listed for dlsym
# (fontpath.c looks every Fc function up by name), from the riscos-gtk SDK.
EXTRA=
if printf '%s\n' $LIBS | grep -q '/libawt\.a$'; then
  $T-gcc -O2 -fno-stack-protector -I$P/include/fc -I$P/include -c $P/src/riscos_fcglue.c -o $P/lib/riscos_fcglue.o
  EXTRA="$P/lib/riscos_fcglue.o $P/lib/fontconfig/libfontconfig.a $P/lib/fontconfig/libexpat.a"
  LIBS="$LIBS $P/lib/fontconfig/libfontconfig.a $P/lib/fontconfig/libexpat.a $P/lib/riscos_fcglue.o"
fi
RISCOS_LIBC=/opt/rtc/tc/arm-riscos-gnueabihf/lib/libunixlib.a python3 $P/gen-symtab.py $T-nm $P/lib/riscos_symtab.c $LIBS
$T-gcc -O2 -fno-stack-protector -c $P/lib/riscos_symtab.c -o $P/lib/riscos_symtab.o
$T-gcc -O2 -fno-stack-protector -c $P/src/riscos_dl.c -o $P/lib/riscos_dl.o
# riscos_compat.o goes in through configure's extra ldflags; rebuild it so
# source edits are picked up (the cmdline below names it).
$T-gcc -O2 -fno-stack-protector -I$P/include -c $P/src/riscos_compat.c -o $P/lib/riscos_compat.o
ORIG=$(cat $L/BUILD_LAUNCHER_java_run_ld.cmdline)
CMD=$(printf '%s' "$ORIG" | sed "s#$L/main.o#$L/main.o $P/lib/riscos_symtab.o $P/lib/riscos_dl.o $EXTRA#")
if [ "$CMD" = "$ORIG" ]; then
  echo "ro-link.sh: $L/main.o not in the link command; symbol table not added" >&2
  exit 1
fi
eval "$CMD"
# Without the table dlsym can't find JNI_CreateJavaVM at run time.
$T-nm $L/java | grep -q ' __riscos_symtab$' || { echo "ro-link.sh: no __riscos_symtab in java" >&2; exit 1; }
ls -la $L/java
