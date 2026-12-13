#!/bin/bash
# Copyright (c) 2026, Andrew Youll. All rights reserved.
# Licensed as OpenJDK: GPL version 2 only, with the Classpath exception.
# JogAmp's own code (gluegen, jogl) stays under its BSD licence.
#
# build-natives.sh: build JOGL's native libraries for RISC OS (mixed:
# position-independent, no UnixLib inside; riscos-crossdev docs/MIXED.md)
#   libgluegen_rt.so   gluegen's JNI side (dlopen/dlsym, buffers, clock)
#   libjogl_mobile.so  EGL + GLES1/GLES3 bindings
#   libjogl_desktop.so desktop GL (GL4bc) + GLU bindings
# from gluegen and jogl v2.5.0 checkouts with port/jogl/*.patch applied
# and their host Ant builds done (that makes the generated JNI sources):
#   ant -Dtarget.sourcelevel=1.8 -Dtarget.targetlevel=1.8 -Dtarget.rt.jar=
# The Java side is the host build's gluegen-rt.jar and jogl-all.jar.
# EGL code is built without __unix__, so EGL's native types are plain
# pointers (eglplatform.h would want X11); the desktop GL code needs only
# the empty stub X11/Xlib.h.
# GL entry points are not linked: JOGL looks every one up at run time
# through eglGetProcAddress, so riscos-mesa (RISC3D) decides where they go.
set -e
G=${JOGAMP:-${OPENJDK_WORK:-$HOME/openjdk-work}/jogamp}; O=${OUT:-$G/ro}
JNI=${JNI_INC:-${OPENJDK_WORK:-$HOME/openjdk-work}/jdk/src/build/riscos-mixed/support/modules_include/java.base}
T=/opt/rtc/tc/bin/arm-riscos-gnueabihf
STUB=$(cd "$(dirname "$0")" && pwd)/stub
CF="-O2 -marm -fPIC -DNDEBUG -I$JNI -I$JNI/riscos -I$JNI/linux"
LF="-shared -nodefaultlibs -Wl,--hash-style=sysv -Wl,-Bsymbolic-functions -Wl,-z,noexecstack"
cc() { o=$1; shift; mkdir -p $(dirname $o); $T-gcc $CF "$@" -c -o $o; }

# gluegen-rt
GS=$G/gluegen/src/native; GI="-I$G/gluegen/build/gensrc/native -I$G/gluegen/build/gensrc/native/Unix -I$GS/common -I$G/gluegen/make/stub_includes/platform"
GO=""
for f in common/Buffers common/JVMUtil common/JVM_JNI8 common/JarUtil \
         common/MachineDataInfoRuntime unix/UnixDynamicLinkerImpl_JNI common/jau_sys_Clock; do
  cc $O/gluegen/$(basename $f).o -D__unix__ $GI $GS/$f.c; GO="$GO $O/gluegen/$(basename $f).o"
done
$T-gcc $LF -Wl,-soname,libgluegen_rt.so -o $O/gluegen/libgluegen_rt.so $GO -lgcc

# jogl common + mobile + desktop
JS=$G/jogl/src/jogl/native; JG=$G/jogl/build/jogl/gensrc/native/jogl
JI="-I$STUB -I$JS -I$JG -I$G/jogl/make/stub_includes/opengl -I$G/jogl/make/stub_includes/egl \
 -I$G/jogl/make/stub_includes/khr \
 -I$G/gluegen/make/stub_includes/platform"
CO=""
for f in EGLContext GLContext GLDebugMessageHandler JVM_JNI8 JoglCommon timespec; do
  cc $O/jogl/common/$f.o $JI $JS/$f.c; CO="$CO $O/jogl/common/$f.o"
done
MO=""
for f in egl/EGLExtImpl_JNI egl/EGL_JNI es1/GLES1Impl_JNI es3/GLES3Impl_JNI; do
  cc $O/jogl/mobile/$(basename $f).o $JI $JG/$f.c; MO="$MO $O/jogl/mobile/$(basename $f).o"
done
DO=""
for f in gl4/GL4bcImpl_JNI gl2/GLUgl2_JNI; do
  cc $O/jogl/desktop/$(basename $f).o -D__unix__ $JI $JG/$f.c; DO="$DO $O/jogl/desktop/$(basename $f).o"
done
$T-gcc $LF -Wl,-soname,libjogl_mobile.so -o $O/jogl/libjogl_mobile.so $CO $MO -lgcc
$T-gcc $LF -Wl,-soname,libjogl_desktop.so -o $O/jogl/libjogl_desktop.so $CO $DO -lgcc
ls -la $O/gluegen/*.so $O/jogl/*.so
