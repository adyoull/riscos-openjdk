# JDKLink: Java for programs that don't hold a Java VM

`libjdklink.so` takes libjvm's place in a RISC OS program (GNU Octave, for
one). The program uses JNI as usual — `JNI_CreateJavaVM`, then `FindClass`,
`CallObjectMethod` and the rest — and each JNI call becomes a request to
**JDKLink's server**, `riscos.jdklink.Server` in `!OpenJDK.lib.jdklink/jar`,
over a loopback socket. Java runs as a task of its own (OpenJDKLink in the
Task Manager), with its own memory, so the program needs no Java unless it
uses it, and still starts on a machine without !OpenJDK.

## How it works
- `JNI_CreateJavaVM` reads `OpenJDK$LinkPort`. If a server answers there, it
  is used: one server serves every program that links libjdklink.
- Otherwise it writes the program's Java options (not the class path) and a
  new port to `<Wimp$ScrapDir>.OpenJDK.LinkArgs`, sets `OpenJDK$LinkPort`, and
  starts `!OpenJDK.LinkServer` with `Wimp_StartTask`. It then waits up to a
  minute for the server to answer. The program must let other tasks run
  while it waits: a program in a TaskWindow does; a desktop program sets a
  wait hook first (below).
- Each connection gives its class path (`-Djava.class.path=`, entries
  separated by `;`; RISC OS names are converted to UnixLib's) and gets a
  class loader of its own.
- Without !OpenJDK (`OpenJDK$Dir` unset), or if the server can't start,
  `JNI_CreateJavaVM` returns `JNI_ERR`, and `jdklink_error()` (in
  `jdklink.h`) says why, for the program to show.
- The server keeps running when programs disconnect. Quit OpenJDKLink from
  the Task Manager.

## Waiting, and speed (1.1)
- A Wimp task outside a TaskWindow (a desktop program such as Octave's GUI)
  calls `jdklink_set_wait_hook(hook)` before `JNI_CreateJavaVM`. libjdklink
  calls the hook over and over while it waits for the server to start and
  for each reply; the hook lets the desktop run (one `Wimp_Poll` with null
  events, say) and makes no JNI calls. The socket is non-blocking, so a
  desktop program never stops in a read.
- The server's task sleeps in `Wimp_PollIdle` between requests, with a poll
  word in the RMA (its address is in `OpenJDK$LinkWord`). After sending a
  request, libjdklink writes the word, so the Wimp gives the server its turn
  at once; the server's task stays in until that request has been served,
  then polls again. An idle server takes about 2% of core 0, a request about
  0.3–0.5 ms (Pi 4), and a long request runs at full speed, the server's
  task coming back as soon as the other tasks have had their turn.
- With an older !OpenJDK (no `OpenJDK$LinkWord`), libjdklink 1.1 still
  works, at the older speed.

## What works
All of JNI's object, class, method, field, string, array, reference and
exception functions, the varargs (`...`), `V` and `A` call forms, local
frames, `Get<T>ArrayElements` (a copy, written back at Release) and
`GetPrimitiveArrayCritical` (also a copy). `test/jdklinktest.c` checks 40
things (`desktop` as its second argument tests the wait hook); it passes on Linux and on RISC OS (Pi 4, mixed-linked).

## What can't cross the socket
- **Native methods in the program.** `RegisterNatives` succeeds but
  registers nothing: Java calling such a method gets `UnsatisfiedLinkError`.
  (A later version could send "call native" requests back to the program.)
- Direct buffers (`NewDirectByteBuffer` gives null), `AllocObject`.
- `MonitorEnter`/`MonitorExit` succeed and do nothing.
- Nonvirtual calls are made virtually.
- References are the server's handles, not addresses, and each call is a
  round trip over the loopback socket.

## Linking it
Mixed-linked, as riscos-crossdev builds such programs: the program has
UnixLib and exports what the library uses.

    arm-riscos-gnueabihf-gcc -rdynamic -o prog prog.o -Wl,--no-as-needed libjdklink.so \
      $(riscos-mixed-exports libjdklink.so) -Wl,--hash-style=sysv

Ship `libjdklink.so` with the program (for example in its `lib`, found
through `<prog>$LD$Env`). `jni.h` and `jni_md.h` are OpenJDK's (in the SDK
zip, or a built JDK's `include` and `include/linux`).

## Building
`build.sh` builds `out/libjdklink.so`, `out/jdklink.jar` and the test
(`out/jdklinktest`, `out/LinkTest.class`). With `-DJDKLINK_HOST`,
`jdklink.c` builds on Linux and connects to a server on `JDKLINK_PORT`.
