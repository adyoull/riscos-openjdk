# JNA on RISC OS

`build.sh` builds JNA 5.15.0's native part (jnidispatch 7.0.2) with libffi
3.4.6 for the mixed build. `ro-mixed-link.sh` and `jogl/javagl-link.sh` link
`libjnidispatch.so` NEEDED into `bin.java` and `bin.javagl`, as a mixed
program can only `dlopen` the libraries it was linked with, and
`jna.boot.library.path` defaults to the JDK's `lib` (patch 0055), so a
program's own `jna.jar` loads it from there.

- Works with JNA 5.0 and later. 5.14 on expect native 7.x; 5.0 to 5.13
  expect 6.x, and `dispatch-riscos.patch` gives them the version they ask
  for. That's safe because the JNI interface is the same apart from the
  varargs fixed-argument count (2 bits in 6.x, 8 bits in 7.x, both at bit
  7, with nothing above), which 7.x reads correctly from either. Tested on
  the Pi with JNA 5.0.0, 5.13.0 and 5.15.0 (`tests/JnaOld.java`: calls,
  strings, varargs `snprintf`, a `qsort` callback). JNA 4.x (native 5.x)
  isn't supported.
- `Native.load("c", ...)` (and libm, libpthread, libdl, librt, libutil)
  finds UnixLib's functions in the program: our copy of crossdev's libdl
  stub (`port/libdl/dlstub.c`) maps those names to the program's scope.
- Other native libraries can only be used if they're linked into the
  program as well.
- Checked on the Pi 4: calls into the C library, `snprintf`, `qsort` with a
  Java callback (libffi closures), memory, and an interface loaded from "c"
  (`tests/JnaTest.java`, `tests/JnaLibc.java`).
- As on Linux armhf, a variadic function's `double` arguments need JNA's
  varargs calling convention (the fixed-argument count).
