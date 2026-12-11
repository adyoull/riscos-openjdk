#!/bin/bash
# ro-image.sh: make the runtime image for RISC OS (lib/modules etc.) from the
# RISC OS build's compiled classes. The image is platform-neutral Java apart
# from lib/jvm.cfg; the VM is linked into bin/java (static), so only modules
# without native libraries of their own go in (or ones whose natives are
# linked into the static launcher: java.base).
#   ro-image.sh            the default set below
#   ro-image.sh java.base  just java.base
set -e
J=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk; B=$J/src/build/riscos; S=$J/src/src; R=$J/roimg
JDK=/usr/lib/jvm/java-25-openjdk-amd64/bin
DEFAULT="java.base java.logging java.xml java.net.http java.naming java.sql
 java.transaction.xa java.scripting java.compiler jdk.compiler jdk.internal.opt
 jdk.zipfs jdk.charsets jdk.unsupported jdk.httpserver jdk.jartool
 java.security.sasl jdk.naming.dns
 java.prefs java.management jdk.management java.rmi java.management.rmi"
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
    cp -RL $B/jdk/lib/security $l/
    args+=(--libs $l --config $B/support/modules_conf/java.base)
  elif [ -d $B/support/modules_conf/$m ]; then
    args+=(--config $B/support/modules_conf/$m)
  fi
  run $JDK/jmod create "${args[@]}" $R/jmods/$m.jmod
done
run $JDK/jlink --module-path $R/jmods --add-modules $(echo $MODS | tr ' ' ',') --output $R/image
echo "image in $R/image ($(echo $MODS | wc -w) modules): copy lib/, conf/ and release beside bin.java on RISC OS"
