#!/bin/bash
# ro-make.sh TARGET LOG
cd ${OPENJDK_WORK:-$HOME/openjdk-work}/jdk/src && PATH=/opt/rtc/tc/bin:$PATH env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS make CONF=riscos "$1" > ${OPENJDK_WORK:-$HOME/openjdk-work}/jdk/$2 2>&1; echo rc=$?
