#!/bin/bash
# Copyright (c) 2026, Andrew Youll. All rights reserved.
# DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
# Licensed as OpenJDK: GPL version 2 only, with the Classpath exception.
#
# javagl-link.sh: link bin/javagl, the mixed java launcher for OpenGL
# programs (JOGL). It is ro-mixed-link.sh's java plus, as NEEDED libraries,
# JOGL's natives (libgluegen_rt, libjogl_mobile, libjogl_desktop) and
# riscos-mesa's libEGL, libOSMesa and libMesaGPU. crossdev's mixed dlopen
# only finds libraries loaded at start-up, so JOGL's System.loadLibrary and
# its dlopen of libEGL need them there. Plain java stays free of Mesa.
# Run after ro-mixed-link.sh (it reuses the objects that left in $P/lib).
# The Mesa libraries are only linked against, not shipped: at run time
# they come from !MesaLibs (LD_LIBRARY_PATH .../MesaLibs:).
set -e
J=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk; P=$J/port; B=$J/src/build/riscos-mixed; O=$J/romixed
M=$B/support/modules_libs
T=/opt/rtc/tc/bin/arm-riscos-gnueabihf
G=${JOGL_RO:-${OPENJDK_WORK:-$HOME/openjdk-work}/jogamp/ro}
LIBS=$M/java.base/server/libjvm.so
for f in libjava libjli libverify libzip libjimage libnet libnio libsyslookup; do
  LIBS="$LIBS $M/java.base/$f.so"
done
for f in $(find $M -mindepth 2 -maxdepth 2 -name '*.so' ! -path '*/java.base/*' \
           ! -name libjawt.so ! -name libjsig.so ! -name libj2gss.so | sort); do
  LIBS="$LIBS $f"
done
# The Wimp layer as packaged (the repo's port/awt build), not a stale copy.
W=${RISCOSWIMP:-${OPENJDK_WORK:-$HOME/openjdk-work}/riscos-openjdk/port/awt/libriscoswimp.so}
[ -f $W ] || W=$P/awt/libriscoswimp.so
if [ -f $W ]; then LIBS="$LIBS $W"; fi
JNAL=${OPENJDK_WORK:-$HOME/openjdk-work}/riscos-openjdk/port/jna/libjnidispatch.so
if [ -f $JNAL ]; then LIBS="$LIBS $JNAL"; fi
GL="$G/gluegen/libgluegen_rt.so $G/jogl/libjogl_mobile.so $G/jogl/libjogl_desktop.so"
MESA="$G/mesa/libMesaGPU.so.1 $G/mesa/libOSMesa.so.8 $G/mesa/libEGL.so.1"
EXTRA="$P/lib/riscos_mixed.o"
if [ -f $M/java.desktop/libfontmanager.so ]; then
  EXTRA="$EXTRA $P/lib/riscos_fcglue.o -Wl,--whole-archive $P/lib/fontconfig/libfontconfig.a -Wl,--no-whole-archive $P/lib/fontconfig/libexpat.a"
fi
mkdir -p $O/bin $O/jogl
$T-gcc -rdynamic -O1 -o $O/bin/javagl $B/support/native/java.base/java/main.o \
  $P/lib/riscos_compat.o $EXTRA \
  -Wl,--whole-archive $P/lib/mixed/libdl.a -Wl,--no-whole-archive \
  -Wl,--no-as-needed $LIBS $GL $MESA \
  $(/opt/rtc/tc/bin/riscos-mixed-exports $LIBS $GL $MESA) \
  -lstdc++ -Wl,--hash-style=sysv
$T-strip $O/bin/javagl
for f in $GL; do $T-strip --strip-unneeded -o $O/jogl/$(basename $f) $f; done
$T-readelf -d $O/bin/javagl | grep NEEDED | sed 's/.*\[\(.*\)\]/\1/' | tr '\n' ' '; echo
ls -la $O/bin/javagl $O/jogl
