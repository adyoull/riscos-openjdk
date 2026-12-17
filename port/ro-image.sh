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

# ro-image.sh: make the runtime image for RISC OS (lib/modules etc.) from the
# RISC OS build's compiled classes. The image is platform-neutral Java apart
# from lib/jvm.cfg; the VM is linked into bin/java (static), so only modules
# without native libraries of their own go in (or ones whose natives are
# linked into the static launcher: java.base).
#   ro-image.sh            the default set below (jshell's: jdk.jdi, attach and
#                          jdwp.agent are there for its module graph only; jshell
#                          runs with --execution local, so their natives aren't needed)
#   ro-image.sh java.base  just java.base
set -e
J=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk; B=$J/src/build/riscos; S=$J/src/src; R=$J/roimg
JDK=/usr/lib/jvm/java-25-openjdk-amd64/bin
DEFAULT="java.base java.logging java.xml java.net.http java.naming java.sql
 java.transaction.xa java.scripting java.compiler jdk.compiler jdk.internal.opt
 jdk.zipfs jdk.charsets jdk.unsupported jdk.httpserver jdk.jartool jdk.net
 java.security.sasl jdk.naming.dns
 java.prefs java.management jdk.management java.rmi java.management.rmi
 java.datatransfer java.desktop
 jdk.jshell jdk.jdi jdk.attach jdk.internal.jvmstat jdk.jdwp.agent jdk.internal.le jdk.internal.ed jdk.internal.md"
MODS=${*:-$DEFAULT}
run() { env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS "$@"; }
rm -rf $R; mkdir -p $R/jmods
for m in $MODS; do
  [ -d $B/jdk/modules/$m ] || { echo "ro-image.sh: no classes for $m" >&2; exit 1; }
  c=$R/cls/$m; mkdir -p $c; cp -a $B/jdk/modules/$m/. $c/; rm -f $c/_the.*
  args=(--class-path $c --module-version 25.0.5-internal --target-platform linux-arm)
  # Legal notices: the build's copy, else the module's own from the source.
  if [ -d $B/support/modules_legal/$m ]; then args+=(--legal-notices $B/support/modules_legal/$m)
  elif [ -d $S/$m/share/legal ]; then args+=(--legal-notices $S/$m/share/legal); fi
  if [ $m = java.base ]; then
    l=$R/libs/java.base; mkdir -p $l
    # All three are needed at run time (time zones, cacerts/default.policy); fail if missing.
    cp $B/jdk/lib/jvm.cfg $B/jdk/lib/tzdb.dat $l/
    # CDS: the class list for -Xshare:dump on the machine (a cross build
    # can't run the target VM to make one; JDK 25's own list is the same).
    if [ -f $B/jdk/lib/classlist ]; then cp $B/jdk/lib/classlist $l/
    else cp $(dirname $JDK)/lib/classlist $l/; fi
    cp -RL $B/jdk/lib/security $l/
    args+=(--libs $l --config $B/support/modules_conf/java.base)
  else
    [ -d $B/support/modules_conf/$m ] && args+=(--config $B/support/modules_conf/$m)
    # Data files a module keeps in lib (java.desktop's psfont properties).
    if [ -d $B/support/modules_libs/$m ]; then
      l=$R/libs/$m; mkdir -p $l
      find $B/support/modules_libs/$m -maxdepth 1 -type f ! -name '*.so' ! -name '*.debuginfo' -exec cp {} $l/ \;
      [ -n "$(ls $l)" ] && args+=(--libs $l)
    fi
  fi
  run $JDK/jmod create "${args[@]}" $R/jmods/$m.jmod
done
run $JDK/jlink --module-path $R/jmods --add-modules $(echo $MODS | tr ' ' ',') --output $R/image
echo "image in $R/image ($(echo $MODS | wc -w) modules): copy lib/, conf/ and release beside bin.java on RISC OS"
