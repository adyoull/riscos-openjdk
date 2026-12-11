#!/bin/bash
# ro-link.sh: link the static RISC OS java with its symbol table.
# Run after `make static-launcher-only` (which links java once without it).
set -e
J=${OPENJDK_WORK:-$HOME/openjdk-work}/jdk; P=$J/port; L=$J/src/build/riscos/support/static-native/launcher
T=/opt/rtc/tc/bin/arm-riscos-gnueabihf
LIBS=$(tr ' ' '\n' < $L/BUILD_LAUNCHER_java_run_ld.cmdline | grep '\.a$')
RISCOS_LIBC=/opt/rtc/tc/arm-riscos-gnueabihf/lib/libunixlib.a python3 $P/gen-symtab.py $T-nm $P/lib/riscos_symtab.c $LIBS
$T-gcc -O2 -fno-stack-protector -c $P/lib/riscos_symtab.c -o $P/lib/riscos_symtab.o
$T-gcc -O2 -fno-stack-protector -c $P/src/riscos_dl.c -o $P/lib/riscos_dl.o
# riscos_compat.o goes in through configure's extra ldflags; rebuild it so
# source edits are picked up (the cmdline below names it).
$T-gcc -O2 -fno-stack-protector -I$P/include -c $P/src/riscos_compat.c -o $P/lib/riscos_compat.o
ORIG=$(cat $L/BUILD_LAUNCHER_java_run_ld.cmdline)
CMD=$(printf '%s' "$ORIG" | sed "s#$L/main.o#$L/main.o $P/lib/riscos_symtab.o $P/lib/riscos_dl.o#")
if [ "$CMD" = "$ORIG" ]; then
  echo "ro-link.sh: $L/main.o not in the link command; symbol table not added" >&2
  exit 1
fi
eval "$CMD"
# Without the table dlsym can't find JNI_CreateJavaVM at run time.
$T-nm $L/java | grep -q ' __riscos_symtab$' || { echo "ro-link.sh: no __riscos_symtab in java" >&2; exit 1; }
ls -la $L/java
