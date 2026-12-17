#!/bin/bash
# Copyright (c) 2026, Andrew Youll. All rights reserved.
# Licensed as OpenJDK: GPLv2 with the Classpath Exception.
# Builds the RISC OS Wimp layer (M5): libriscoswimp.so (mixed build; then
# rerun ro-mixed-link.sh, which links it NEEDED) and the Java classes.
set -e
cd "$(dirname "$0")"
T=/opt/rtc/tc/bin/arm-riscos-gnueabihf
INC=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk/src/build/riscos-mixed/support/modules_include/java.base
$T-gcc -O2 -marm -fPIC -Wall -I$INC -I$INC/linux -c ${OPENJDK_WORK:-$HOME/openjdk-work}/jdk/src/src/java.desktop/unix/native/libriscoswimp/riscos_wimp.c -o riscos_wimp.o
$T-gcc -O2 -marm -fPIC -Wall -I$INC -I$INC/linux -c ${OPENJDK_WORK:-$HOME/openjdk-work}/jdk/src/src/java.desktop/unix/native/libriscoswimp/riscos_sprites.c -o riscos_sprites.o
$T-gcc -O2 -marm -fPIC -Wall -I$INC -I$INC/linux -c ${OPENJDK_WORK:-$HOME/openjdk-work}/jdk/src/src/java.desktop/unix/native/libriscoswimp/riscos_pointer.c -o riscos_pointer.o
$T-gcc -O2 -marm -fPIC -Wall -I$INC -I$INC/linux -c ${OPENJDK_WORK:-$HOME/openjdk-work}/jdk/src/src/java.desktop/unix/native/libriscoswimp/riscos_xfer.c -o riscos_xfer.o
$T-gcc -O2 -marm -fPIC -Wall -I$INC -I$INC/linux -c ${OPENJDK_WORK:-$HOME/openjdk-work}/jdk/src/src/java.desktop/unix/native/libriscoswimp/riscos_iconbar.c -o riscos_iconbar.o
$T-gcc -O2 -marm -fPIC -Wall -I$INC -I$INC/linux -c ${OPENJDK_WORK:-$HOME/openjdk-work}/jdk/src/src/java.desktop/unix/native/libriscoswimp/riscos_print.c -o riscos_print.o
$T-gcc -shared -nodefaultlibs -o libriscoswimp.so riscos_wimp.o riscos_sprites.o riscos_xfer.o riscos_pointer.o riscos_iconbar.o riscos_print.o -Wl,-soname,libriscoswimp.so \
  -Wl,--hash-style=sysv -Wl,-Bsymbolic-functions -Wl,-z,noexecstack -lgcc
rm -rf java/out && mkdir -p java/out
${JAVAC:-/usr/lib/jvm/java-25-openjdk-amd64/bin/javac} --release 25 -d java/out java/SwingDemo.java
ls -la libriscoswimp.so java/out
