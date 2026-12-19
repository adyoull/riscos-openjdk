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
- The server quits by itself 2 minutes after the last program goes (or
  `OpenJDK$LinkLinger` seconds, read when it starts; 0 keeps it until it's
  quit), unsetting `OpenJDK$LinkPort`; the next program starts it again.
  It can also be quit from the Task Manager, or at a desktop shutdown:
  while programs are connected, it first asks "Java is in use by: Octave.
  Quit Java anyway?", and Cancel stops the quit (it objects to
  Message_PreQuit).

## Who is connected: Link_log (1.2)
libjdklink 1.2 tells the server the program's name and task handle (its
Wimp task's, a TaskWindow's for a program in one, otherwise the program's
own name). The server writes one line per event to
`<Wimp$ScrapDir>.OpenJDK.Link_log`, new each time it starts:

    18:20:05 start: port 54200, quits 120 s after the last program goes
    18:20:07 connect Octave (&54E03A10), 1 connected
    18:41:12 disconnect Octave: clean (DestroyJavaVM), 3,412 requests, 0 connected
    18:43:12 no programs for 120 s
    18:43:12 quit

A program that ends without DestroyJavaVM is "lost". If the server is quit
while a program is connected, the program's next JNI call fails (results
are NULL or 0), and `jdklink_error()` says "Java's link server was quit, or
stopped"; the program can start it again with DestroyJavaVM, then
JNI_CreateJavaVM. No Java exception can be made pending then: there is no
Java left to make one.

## Waiting, and speed (1.1, 1.3)
- A Wimp task outside a TaskWindow (a desktop program such as Octave's GUI)
  calls `jdklink_set_wait_hook(hook)` before `JNI_CreateJavaVM`. libjdklink
  calls the hook over and over while it waits for the server to start and
  for each reply; the hook lets the desktop run (one `Wimp_Poll` with null
  events, say) and makes no JNI calls. The socket is non-blocking, so a
  desktop program never stops in a read.
- (1.3) `jdklink_set_wait_hook2(hook)` is the same, but the hook is told how
  long the current wait has lasted, in centiseconds (from when the request
  was sent, or the server was started). A desktop program can then poll at
  once while a wait is short and rest (Wimp_PollIdle with a deadline of a
  few cs) once it's long, so a long Java call doesn't keep core 0 busy.
- (1.3) `jdklink_lost()` is non-zero once the server has gone (it was quit,
  or stopped): calls then fail until DestroyJavaVM and a new
  JNI_CreateJavaVM. `jdklink_error()` says so too, with the words "link
  server was quit".
- The server's task sleeps in `Wimp_PollIdle` between requests, with a poll
  word in the RMA (its address is in `OpenJDK$LinkWord`). After sending a
  request, libjdklink writes the word, so the Wimp gives the server its turn
  at once; the server's task stays in until that request has been served,
  then polls again. An idle server takes about 2% of core 0, a request about
  0.3–0.5 ms (Pi 4), and a long request runs at full speed, the server's
  task coming back as soon as the other tasks have had their turn.
- With an older !OpenJDK (no `OpenJDK$LinkWord`), libjdklink 1.1 still
  works, at the older speed.

## Caching (1.4)
Each JNI call is a round trip, and some programs look the same things up
over and over (GNU Octave asks for its classes and methods on every call).
libjdklink 1.4 keeps:
- **classes found by name:** FindClass returns a global reference that it
  keeps for the connection, and DeleteLocalRef on it does nothing;
- **method and field IDs** of those classes, by name and signature.
A repeated FindClass, Get*MethodID or Get*FieldID then costs nothing, and
neither does deleting the class's reference. The caches are emptied by
DestroyJavaVM. Set `JDKLink$NoCache` (or `JDKLINK_NOCACHE`) to turn this
off. `test/jdklinktest.c` check 40 times the pattern.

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
