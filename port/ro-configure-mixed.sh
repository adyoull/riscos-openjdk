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

# Configure OpenJDK 25 for RISC OS (arm-riscos-gnueabihf), mixed linking (ro-mixed-cc: UnixLib in the program, JDK libraries shared); management on since 11 Dec (java.lang.management).
J=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk; S=$J/sysroot/usr; P=$J/port
cd $J/src
PATH=/opt/rtc/tc/bin:$PATH CC=$P/ro-mixed-cc CXX=$P/ro-mixed-c++ env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS bash configure --openjdk-target=arm-riscos-gnueabihf \
 --with-boot-jdk=/usr/lib/jvm/java-25-openjdk-amd64 --with-build-jdk=/usr/lib/jvm/java-25-openjdk-amd64 \
 --enable-headless-only --with-jvm-variants=server --with-jvm-features=-cds,-jfr,-g1gc,-parallelgc,-epsilongc,-compiler2,-services,-jvmti \
 --with-debug-level=release --with-native-debug-symbols=none --disable-warnings-as-errors \
 --with-extra-cflags="-I$P/include -include riscos_compat.h -fPIC -DRISCOS_NO_TLS" --with-extra-cxxflags="-I$P/include -include riscos_compat.h -fPIC -DRISCOS_NO_TLS" --with-extra-ldflags="-L$P/lib $P/lib/riscos_compat.o" \
 --with-alsa-include=$S/include --with-alsa-lib=$S/lib/arm-linux-gnueabihf \
 --with-cups-include=$S/include --with-fontconfig-include=$S/include \
 --with-freetype=bundled --with-zlib=bundled --with-libjpeg=bundled --with-giflib=bundled --with-libpng=bundled --with-lcms=bundled \
 --with-conf-name=riscos-mixed > $J/configure-ro-mixed.log 2>&1
echo configure rc=$?
