#!/bin/bash
# build.sh: libjdklink.so (the client), jdklink.jar (the server) and
# jdklinktest (a mixed-linked test program), for !OpenJDK and for programs
# that link libjdklink (GNU Octave). Run from anywhere.
set -e
D=$(cd "$(dirname "$0")" && pwd)
T=${T:-/opt/rtc/tc/bin/arm-riscos-gnueabihf}
J=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk
I=${JNI_INC:-$J/src/build/riscos-mixed/jdk/include}
O=${OUT:-$D/out}
mkdir -p $O/classes
# the client: a shared library whose UnixLib names the program supplies
$T-gcc -O2 -fPIC -Wall -Wextra -Wno-unused-parameter -I$I -I$I/linux -c $D/jdklink.c -o $O/jdklink.o
$T-gcc -shared -nodefaultlibs -Wl,-soname,libjdklink.so -Wl,--hash-style=sysv -o $O/libjdklink.so $O/jdklink.o -lgcc
# the server
javac --release 21 -d $O/classes $D/server/riscos/jdklink/Server.java
(cd $O/classes && jar cf $O/jdklink.jar riscos)
# the test: mixed-linked, as GNU Octave is
$T-gcc -O2 -Wall -I$I -I$I/linux -c $D/test/jdklinktest.c -o $O/jdklinktest.o
$T-gcc -rdynamic -o $O/jdklinktest $O/jdklinktest.o -Wl,--no-as-needed $O/libjdklink.so \
  $(/opt/rtc/tc/bin/riscos-mixed-exports $O/libjdklink.so) -Wl,--hash-style=sysv
javac --release 21 -d $O $D/test/LinkTest.java
$T-readelf -d $O/libjdklink.so | grep -E 'SONAME|NEEDED|TEXTREL' || true
ls -la $O/libjdklink.so $O/jdklink.jar $O/jdklinktest
# jdklinkhold: holds a connection (for testing the server's log and quit)
$T-gcc -O2 -Wall -I$I -I$I/linux -c $D/test/jdklinkhold.c -o $O/jdklinkhold.o
$T-gcc -rdynamic -o $O/jdklinkhold $O/jdklinkhold.o -Wl,--no-as-needed $O/libjdklink.so \
  $(/opt/rtc/tc/bin/riscos-mixed-exports $O/libjdklink.so) -Wl,--hash-style=sysv
