#!/bin/bash
# Copyright (c) 2026, Andrew Youll. GPL v2 with the Classpath Exception (as OpenJDK).
#
# Builds JNA's native part, libjnidispatch.so, for RISC OS (mixed build):
# JNA 5.15.0 (jnidispatch 7.0.2) with libffi 3.4.6, both -fPIC, for
# arm-riscos-gnueabihf. ro-mixed-link.sh then links it NEEDED into bin.java
# (a mixed program can only dlopen the libraries it was linked with), and
# the launcher points jna.boot.library.path at lib, so a program's own
# jna.jar loads it from there: JNA 5.15 or later 7.x, and (with
# dispatch-riscos.patch) JNA 5.0 to 5.13's native 6.x.
#
# Needs: a JNA checkout at tag 5.15.0 ($JNA), libffi-3.4.6 unpacked ($FFI),
# the JDK's include files ($JI), the cross compiler ($T).
set -e
JNA=${JNA:-${OPENJDK_WORK:-$HOME/openjdk-work}/jna-src/jna}
FFI=${FFI:-${OPENJDK_WORK:-$HOME/openjdk-work}/jna-src/dl/libffi-3.4.6}
JI=${JI:-${OPENJDK_WORK:-$HOME/openjdk-work}/jdk/src/build/riscos-mixed/jdk/include}
T=${T:-/opt/rtc/tc/bin/arm-riscos-gnueabihf}
W=${W:-${OPENJDK_WORK:-$HOME/openjdk-work}/jna-src/work}
D=$(cd "$(dirname "$0")" && pwd)
rm -rf $W; mkdir -p $W/ffi $W/src $W/classes $W/headers $W/obj
# libffi, position independent, static, without static trampolines
(cd $W/ffi && CC="$T-gcc" AR="$T-ar" RANLIB="$T-ranlib" CFLAGS="-O2 -fPIC -marm" \
  $FFI/configure --host=arm-linux-gnueabihf --disable-shared --enable-static --disable-docs \
    --disable-multi-os-directory --disable-exec-static-tramp >/dev/null && make -j2 >/dev/null)
# JNA's Java, for the JNI headers (and Version's numbers, as its ant build sets them)
cp -r $JNA/src/* $W/src/
sed -i 's/String VERSION = "TEMPLATE";/String VERSION = "5.15.0";/; s/String VERSION_NATIVE = "TEMPLATE";/String VERSION_NATIVE = "7.0.2";/' \
  $W/src/com/sun/jna/Version.java
find $W/src -name '*.java' > $W/sources
javac --release 8 -nowarn -d $W/classes -h $W/headers @$W/sources
# our change (dispatch-riscos.patch): older jna.jars (5.0 to 5.13, native
# 6.x) are told the version they expect; see the patch for why that's safe
cp -r $JNA/native $W/native
(cd $W && patch -p1 -s < $D/dispatch-riscos.patch)
for f in dispatch callback; do
  $T-gcc -O2 -marm -fPIC -D_REENTRANT -DNO_JAWT -DFFI_STATIC_BUILD -DHAVE_PROTECTION \
    -DJNA_JNI_VERSION='"7.0.2"' -DCHECKSUM='"5fb98531302accd485c534c452dd952a"' \
    -I$JI -I$JI/linux -I$W/headers -I$W/ffi/include -I$W/native -c $W/native/$f.c -o $W/obj/$f.o
done
$T-gcc -shared -nodefaultlibs -o $D/libjnidispatch.so $W/obj/dispatch.o $W/obj/callback.o $W/ffi/.libs/libffi.a \
  -Wl,-soname,libjnidispatch.so -Wl,--hash-style=sysv -Wl,-Bsymbolic-functions -Wl,-z,noexecstack -lgcc
ls -la $D/libjnidispatch.so
