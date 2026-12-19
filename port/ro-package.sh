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

# ro-package.sh: put the RISC OS application !OpenJDK together, from the
# mixed-linked build (ro-mixed-link.sh: romixed/), the runtime image
# (ro-image.sh: roimg/image) and port/riscos/!OpenJDK (!Boot, !Run, !Help,
# !Sprites). Output: $J/dist/!OpenJDK with RISC OS filetypes as ,xxx
# suffixes, and $J/dist/OpenJDK-riscos.zip of it, with the types in the
# zip's RISC OS extra fields (for SparkFS and InfoZip).
set -e
J=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk; P=$(cd "$(dirname "$0")" && pwd)
M=$J/romixed; I=$J/roimg/image; D=$J/dist/'!OpenJDK'
rm -rf $J/dist; mkdir -p "$D"
for f in "$P"/riscos/'!OpenJDK'/*; do cp -r "$f" "$D/"; done
mkdir -p "$D/bin" "$D/lib/server"
cp $M/bin/java "$D/bin/java,e1f"
for f in $M/lib/*.so; do cp $f "$D/lib/$(basename $f),e1f"; done
cp $M/lib/server/libjvm.so "$D/lib/server/libjvm.so,e1f"
# OpenGL (JOGL): bin.javagl (jogl/javagl-link.sh) is java linked with JOGL's
# natives and riscos-mesa's libraries; the natives go in lib, beside the
# JDK's (JOGL looks there), and JOGL's jars in lib.jogl. Mesa comes from
# !MesaLibs at run time.
if [ -f $M/bin/javagl ]; then
  cp $M/bin/javagl "$D/bin/javagl,e1f"
  for f in $M/jogl/*.so; do cp $f "$D/lib/$(basename $f),e1f"; done
  G=${JOGAMP:-${OPENJDK_WORK:-$HOME/openjdk-work}/jogamp}
  mkdir -p "$D/lib/jogl"
  cp $(find $G/gluegen/build -name gluegen-rt.jar | head -1) "$D/lib/jogl/gluegen-rt.jar,ffd"
  cp $G/jogl/build/jar/jogl-all.jar "$D/lib/jogl/jogl-all.jar,ffd"
fi
# The image: lib (modules, jvm.cfg, tzdb.dat, ct.sym, security, ...),
# conf, legal, release. Text files are Text (fff), the rest Data (ffd).
( cd $I && find . -type f ) | while read -r f; do
  case "$f" in
    *.properties*|*.cfg|*/release|*/conf/*|*/legal/*|*.policy|*.security|*.md|*.txt|*/LICENSE|*/ASSEMBLY_EXCEPTION|*/ADDITIONAL_LICENSE_INFO) t=fff ;;
    *) t=ffd ;;
  esac
  mkdir -p "$D/$(dirname "$f")"
  cp "$I/$f" "$D/$f,$t"
done
# JDKLink's server (port/jdklink: build.sh), for programs linked with libjdklink
JL=$P/jdklink/out/jdklink.jar
if [ -f $JL ]; then cp $JL "$D/lib/jdklink.jar,ffd"; fi
# Licences of the parts that aren't OpenJDK (JOGL, GlueGen, JNA, libffi,
# fontconfig, expat): legal.riscos-port
mkdir -p "$D/legal/riscos-port"
for f in "$P"/riscos/legal-extra/*.txt; do b=$(basename "$f" .txt); cp "$f" "$D/legal/riscos-port/$b,fff"; done
# Java's own fonts (lib/fonts): Noto Emoji (monochrome, SIL OFL 1.1; a
# static Regular instance of google/fonts' NotoEmoji[wght]), the fallback for
# emoji in Java's text (riscos_fcglue.c)
if [ -d "$P"/riscos/fonts ]; then
  mkdir -p "$D/lib/fonts"
  cp "$P"/riscos/fonts/NotoEmoji-Regular.ttf "$D/lib/fonts/NotoEmoji-Regular.ttf,ffd"
  cp "$P"/riscos/fonts/NotoEmoji-OFL.txt "$D/lib/fonts/NotoEmoji-OFL.txt,fff"
fi
# !OpenJDK's icon bar program (BBC BASIC as text, numbered so BASIC needn't
# renumber it), with the port's version: PORT_VERSION, else today's date
PV=${PORT_VERSION:-"$(date '+%-d %b %Y')"}
awk -v pv="$PV" '{ gsub("@PORT@", pv); printf "%d %s\n", NR * 10, $0 }' "$P"/riscos/OpenJDK-RunImage.bas > "$D/!RunImage,ffb"
# The User Guide (docs/guide): !OpenJDK.Guide.index/html (&FAF) and
# Guide.images.*/png (&B60); also a zip of its own
if [ -f "$P"/../docs/guide/index.html ]; then
  mkdir -p "$D/Guide/images"
  cp "$P"/../docs/guide/index.html "$D/Guide/index.html,faf"
  for f in "$P"/../docs/guide/images/*.png; do cp "$f" "$D/Guide/images/$(basename "$f"),b60"; done
  ( cd "$P"/../docs && rm -f $J/dist/OpenJDK-User-Guide.zip && zip -qr $J/dist/OpenJDK-User-Guide.zip guide )
fi
# RiscJAR, the JAR-to-application utility, goes beside it
if [ -d "$P"/riscos/'!RiscJAR' ]; then cp -r "$P"/riscos/'!RiscJAR' $J/dist/; fi
# The zip carries RISC OS filetypes in each entry's Acorn extra field
# (tools/mkrozip.py, as riscos-mesa's): NAME,xxx is stored as NAME of type
# xxx, which SparkFS and InfoZip for RISC OS both unpack. (A plain zip of
# the ,xxx names unpacks as Data files under SparkFS.)
( cd $J/dist && rm -f OpenJDK-riscos.zip && python3 "$P"/tools/mkrozip.py OpenJDK-riscos.zip '!OpenJDK' $( [ -d '!RiscJAR' ] && echo '!RiscJAR' ) )
du -sh "$D"; find "$D" -type f | wc -l; ls -la $J/dist/OpenJDK-riscos.zip
