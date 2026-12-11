#!/bin/bash
# Configure OpenJDK 25 for RISC OS (arm-riscos-gnueabihf), M1 settings; management on since 11 Dec (java.lang.management).
J=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk; S=$J/sysroot/usr; P=$J/port
cd $J/src
PATH=/opt/rtc/tc/bin:$PATH env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS bash configure --openjdk-target=arm-riscos-gnueabihf \
 --with-boot-jdk=/usr/lib/jvm/java-25-openjdk-amd64 --with-build-jdk=/usr/lib/jvm/java-25-openjdk-amd64 \
 --enable-headless-only --with-jvm-variants=server --with-jvm-features=-cds,-jfr,-g1gc,-parallelgc,-epsilongc,-compiler2,-services,-jvmti \
 --with-debug-level=release --with-native-debug-symbols=none --disable-warnings-as-errors \
 --with-extra-cflags="-I$P/include -include riscos_compat.h" --with-extra-cxxflags="-I$P/include -include riscos_compat.h" --with-extra-ldflags="-L$P/lib $P/lib/riscos_compat.o" \
 --with-alsa-include=$S/include --with-alsa-lib=$S/lib/arm-linux-gnueabihf \
 --with-cups-include=$S/include --with-fontconfig-include=$S/include \
 --with-freetype=bundled --with-zlib=bundled --with-libjpeg=bundled --with-giflib=bundled --with-libpng=bundled --with-lcms=bundled \
 --with-conf-name=riscos > $J/configure-ro.log 2>&1
echo configure rc=$?
