#!/bin/bash
# ro-image.sh: make the java.base runtime image for RISC OS (lib/modules etc.)
# from the RISC OS build's compiled classes. The image is platform-neutral Java
# apart from lib/jvm.cfg; the VM is linked into bin/java (static).
set -e
J=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk; B=$J/src/build/riscos; R=$J/roimg
JDK=/usr/lib/jvm/java-25-openjdk-amd64/bin
rm -rf $R; mkdir -p $R/cls $R/libs $R/jmods
cp -a $B/jdk/modules/java.base/. $R/cls/
rm -f $R/cls/_the.*
# All three are needed at run time (time zones, cacerts/default.policy); fail if missing.
cp $B/jdk/lib/jvm.cfg $B/jdk/lib/tzdb.dat $R/libs/
cp -RL $B/jdk/lib/security $R/libs/
env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS $JDK/jmod create --class-path $R/cls --libs $R/libs \
  --config $B/jdk/conf --legal-notices $B/support/modules_legal/java.base \
  --module-version 25.0.5-internal --target-platform linux-arm $R/jmods/java.base.jmod
env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS $JDK/jlink --module-path $R/jmods --add-modules java.base --output $R/image
echo "image in $R/image: copy lib/, conf/ and release beside bin.java on RISC OS (lib/modules is the big one)"
