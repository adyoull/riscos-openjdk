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

# ro-mixed-link.sh: link the mixed RISC OS java (riscos-crossdev
# docs/MIXED.md) and lay out its libraries, after
#   make CONF=riscos-mixed hotspot java.base-libs java.base-launchers <mod>-libs...
# UnixLib, libstdc++, libgcc, crossdev's mixed libdl and fontconfig go in the
# program, exported (-rdynamic); every JDK library is a NEEDED shared library,
# because crossdev's dlopen only finds libraries already loaded, and HotSpot
# and libjli dlopen them by path (the leaf name matches).
# Output: $J/romixed/bin/java, lib/<name>.so, lib/server/libjvm.so.
set -e
J=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk; P=$J/port; B=$J/src/build/riscos-mixed; O=$J/romixed
M=$B/support/modules_libs
T=/opt/rtc/tc/bin/arm-riscos-gnueabihf
# The VM first, then java.base, then the rest; libjsig (only for
# LD_PRELOAD) and libjawt (X11 embedding) are left out.
LIBS=$M/java.base/server/libjvm.so
for f in libjava libjli libverify libzip libjimage libnet libnio libsyslookup; do
  LIBS="$LIBS $M/java.base/$f.so"
done
for f in $(find $M -mindepth 2 -maxdepth 2 -name '*.so' ! -path '*/java.base/*' \
           ! -name libjawt.so ! -name libjsig.so ! -name libj2gss.so | sort); do
  LIBS="$LIBS $f"
done
# crossdev's mixed libdl (1.15-mwc4 or later, with the SONAME-by-leaf
# match: libjli and HotSpot open libraries by full path), from a
# riscos-crossdev checkout in $RCD (default ${OPENJDK_WORK:-$HOME/openjdk-work}/xdev).
RCD=${RCD:-${OPENJDK_WORK:-$HOME/openjdk-work}/xdev}
mkdir -p $P/lib/mixed
# (our copy of crossdev's libdl stub: it also maps libc.so to the program, for JNA)
DLSTUB=$(cd "$(dirname "$0")" && pwd)/libdl/dlstub.c
[ -f $DLSTUB ] || DLSTUB=$RCD/toolchain/libdl/dlstub.c
$T-gcc -O2 -mfpu=vfpv3 -mfloat-abi=hard -fstack-clash-protection -Wall -Werror -c $DLSTUB -o $P/lib/mixed/dlstub.o
rm -f $P/lib/mixed/libdl.a; $T-ar rcs $P/lib/mixed/libdl.a $P/lib/mixed/dlstub.o
# The RISC OS Wimp layer (M5), when built (port/awt/libriscoswimp.so)
# (this repo's port/awt build, not a stale copy elsewhere)
W=${RISCOSWIMP:-$(cd "$(dirname "$0")" && pwd)/awt/libriscoswimp.so}
[ -f $W ] || W=$P/awt/libriscoswimp.so
if [ -f $W ]; then LIBS="$LIBS $W"; fi
# JNA's native part (port/jna/build.sh): NEEDED, so JNA can open it
JNAL=$(cd "$(dirname "$0")" && pwd)/jna/libjnidispatch.so
if [ -f $JNAL ]; then LIBS="$LIBS $JNAL"; fi
EXTRA="$P/lib/riscos_mixed.o"
$T-gcc -O2 -fno-stack-protector -c $P/src/riscos_mixed.c -o $P/lib/riscos_mixed.o
$T-gcc -O2 -fno-stack-protector -I$P/include -c $P/src/riscos_compat.c -o $P/lib/riscos_compat.o
# With java.desktop: fontconfig, all of it (fontpath.c looks every Fc
# function up with dlsym), and the glue that sets it up for RISC OS.
if [ -f $M/java.desktop/libfontmanager.so ]; then
  $T-gcc -O2 -fno-stack-protector -I$P/include/fc -I$P/include -c $P/src/riscos_fcglue.c -o $P/lib/riscos_fcglue.o
  EXTRA="$EXTRA $P/lib/riscos_fcglue.o -Wl,--whole-archive $P/lib/fontconfig/libfontconfig.a -Wl,--no-whole-archive $P/lib/fontconfig/libexpat.a"
fi
rm -rf $O; mkdir -p $O/bin $O/lib/server
$T-gcc -rdynamic -O1 -o $O/bin/java $B/support/native/java.base/java/main.o \
  $P/lib/riscos_compat.o $EXTRA \
  -Wl,--whole-archive $P/lib/mixed/libdl.a -Wl,--no-whole-archive \
  -Wl,--no-as-needed $LIBS \
  $(/opt/rtc/tc/bin/riscos-mixed-exports $LIBS) \
  -lstdc++ -Wl,--hash-style=sysv
# Stripped: the debug information would be most of the size. The dynamic
# symbols stay (the libraries and dlsym need them).
$T-strip $O/bin/java
for f in $LIBS; do
  case $f in */server/*) d=$O/lib/server ;; *) d=$O/lib ;; esac
  $T-strip --strip-unneeded -o $d/$(basename $f) $f
done
$T-readelf -d $O/bin/java | grep NEEDED | sed 's/.*\[\(.*\)\]/\1/' | tr '\n' ' '; echo
ls -la $O/bin/java; du -sh $O/lib
