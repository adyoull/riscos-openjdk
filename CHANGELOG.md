# Changelog

OpenJDK 25 for RISC OS (jdk25u, tag `jdk-25.0.5-ga`). The JDK changes are the
patches in `patches/` (applied with `git am` on the tag). Newest first.

## 28 Dec 2026 — release 25.0.5-riscos1.5 (port build 57)

Fixes from Chris's reports of Aladin (aladin.cds.unistra.fr/java/Aladin.jar)
on RISC OS on Linux with MWC. Patches 0068 to 0070.

- **`OpenJDK$MWC` is enough by itself** (patch 0068). Without
  `UnixLib$MWCFaults`, UnixLib can't let a worker-core thread repair a
  fault, so HotSpot's first implicit null check on a worker stopped Java at
  start. The launcher now sets `UnixLib$MWCFaults` around the
  `pthread_create` that brings MWC up (UnixLib reads it only then), and
  only if it isn't set already, then removes it again. Tested on the Pi 4
  (MWC 1.27): Aladin with only `OpenJDK$MWC` ran with 21 threads on the
  workers and quit cleanly; `UnixLib$MWCFaults` was unset before and after.
- **`InetAddress.getLocalHost` gives `localhost`** when the computer's own
  name is in neither `InetDBase:Hosts` nor the DNS (patch 0069), as it
  often isn't on RISC OS. Aladin's SAMP hub threw UnknownHostException at
  start.
- **Heavyweight children are no longer painted over** (patch 0070).
  Swing's RepaintManager paints a frame with `g.setClip(rect)`, which
  replaced the clip that keeps child windows out, so a JFrame's content
  pane painted over the JApplet inside it (Aladin's sky view, toolbar and
  panels were grey or half drawn). The toolkit now uses
  `SunGraphics2D.constrain`, which `setClip` can't widen. Aladin draws
  completely on the Pi, on core 0 and on the workers.
- Tested with Aladin 12.0 on the Pi 4: DSS2 colour of M31 and M51, typed
  commands with Return, 41,347 collections listed, a clean quit.
- Checked for regressions on the Pi 4 (MWC 1.27): SwingDemo4 on core 0 and
  with only `OpenJDK$MWC` (scrolling redraws), ImageJ (a new image, a
  selection drawn on its canvas, menus), the WorldWind globe with javagl
  (the GL canvas beside the Swing layer panel) and Logisim all draw and quit
  cleanly.
- Not ours: Sesame (Aladin's name lookup, "M31") at cds.unistra.fr now
  redirects to vizier.cfa.harvard.edu, which didn't answer from the Pi or
  from Chrome on a Mac (28 Dec), so object names fail with "Unknown
  astronomical object ... or network access failed". Coordinates work.

## 26 Dec 2026 — release 25.0.5-riscos1.4 (port build 56)

Build 56 is build 55 below with UnixLib 5.0.3.19:

- `bin/java` and `bin/javagl` relinked with UnixLib 5.0.3.19 (from
  5.0.3.17). Nothing else changed: the libraries, the class image and
  RiscJAR are build 55's.
- What 5.0.3.19 brings Java: `pthread_join` on core 0 no longer waits for
  ever for a worker-core thread that ended without `pthread_exit` (P185);
  `getenv` keeps each thread's last 8 values (P186); fixes for desktop
  programs that repaired a fault (P183, P184). Java already turns on
  UnixLib's worker default for `OpenJDK$MWC`, so the new core count rule
  changes nothing for it.
- Tested on the ARMX6 with MWC 1.24: on core 0 the test set, Npe 11 times
  and Sof 41 times all pass (60 runs, nothing on stderr); on the worker
  cores the set and Sof 10 times pass (19 runs, Par 2.64x with 4 threads,
  no faulted threads); two programs at once, Npe and Sof, 12 of 12.

### Port build 55 (25 Dec 2026)

- **A stack overflow or a null pointer no longer sometimes stops Java**
  (patch 0067). HotSpot's signal handler writes to its event logs (a stack
  overflow unprotects the guard pages and records the StackOverflowError;
  an implicit null check records the exception), and each log takes a
  lock. If another thread held it, the handler waited, and UnixLib 5.0.3.17
  stops the program ("A signal handler waited for a lock that another
  thread holds"): 3 Sof runs in 30. On RISC OS the event logs are now off
  by default (they're only for crash reports);
  `-XX:+UnlockDiagnosticVMOptions -XX:+LogEvents` turns them on. Leaving
  out only the memory-protection entry wasn't enough (37 in 40). UnixLib's
  team found the lock with us.
- **RiscJAR 0.16:** 0.15 gave its helper the scratch directory as
  `<Wimp$ScrapDir>.OpenJDK.RiscJAR`, unexpanded (an Obey file doesn't
  expand variables in a program's arguments). Java could make a file there
  but not rename one, so RiscJAR waited 90 seconds and found nothing. It
  writes the names out in full now, still in pieces. Found by dragging
  Daniel's JAR onto RiscJAR on the ARMX6: with 0.16 it finds the main
  class, makes `!Smart`, and `!Smart` runs and quits through its "Exit?"
  question.
- Everything in build 54 below (RISC OS or Unix names, Unix-style
  `user.home`, JGoodies' exit dialog), with UnixLib 5.0.3.17.
- **Tested on the ARMX6 (MWC 1.18):** the core-0 set; Npe 10 more times;
  Sof 50 runs in 50 with build 55 and no options (40 in 40 with build 54
  and `-XX:-LogEvents`, which showed the cause); RiscJAR 0.16 with
  Daniel's JAR, as above.

## 23 Dec 2026 — port build 54 (from Daniel Hanlon's report on riscos1.3)

- **RiscJAR 0.15:** a JAR with a long name (Daniel's
  `smart-client-showcase-24/09/0/jar`) stopped RiscJAR with "String too
  long": the helper's command line, built as one BASIC string, passed 255
  characters. It's written in pieces now, with the `<…$Dir>` variables.
  The error also left the helper's `Run` file open, so every later drag
  failed with "This file is already open"; the error handler now closes
  any file RiscJAR had open.
- **RISC OS or Unix names** for `-jar`, the class path and a source file
  (patch 0065): a whole RISC OS name (a disc, `<Var>`, `$.`, `@.`, `^.`,
  `&.`, `%.`, `\.`) is converted, as before; any other name is taken as
  Unix unless there's no such file and there is one by its RISC OS reading,
  so `java -jar showcase-24/09/0/jar` finds `showcase-24.09.0.jar`.
- **`user.home`, `user.dir` and `java.io.tmpdir` are Unix-style** (0065).
  UnixLib gives the home directory as a RISC OS path, and
  `user.home + "/x"` made a name half of each form: the showcase's log
  file, `%h/java%u.log`, couldn't be made.
- **A JAR's task name keeps its dots** (0065): `showcase-24.09.0.jar` was
  the task "0".
- **A window is at most the size of the screen** (0066). JGoodies' dialogs
  call `setSize(width, Integer.MAX_VALUE)` to lay out at a width, and the
  toolkit allocated a backing image that size, which ran out of memory on
  the event thread. The showcase's "Exit?" question never appeared, so its
  close icon did nothing and a desktop shut-down couldn't finish (Daniel's
  "couldn't get it to quit"). Tested on the ARMX6: close icon, "Exit
  JGoodies Showcase?", Yes, and it ends (return code 0).
- `java` and `javagl` are linked with **UnixLib 5.0.3.17** (libunixlib.a
  sha256 80e3cce2…; rc2 for the tests below, then the final).
- **Tested on the ARMX6 (MWC 1.18):** Daniel's JAR by its whole RISC OS
  name and by the RISC OS leaf alone; `user.home` absolute and existing;
  the showcase as the task "smart-client-showcase-24.09.0" with its log
  file in `<Choices$Write>`; the core-0 and worker sets (Par 2.61×); two
  Java fault-test programs at once, 8 of 8. Sof once ended with UnixLib's
  "pthread_yield called with context switching disabled" (1 run in 9),
  reported to UnixLib. With the 5.0.3.17 final, 3 Sof runs in 30 end with
  UnixLib's "A signal handler waited for a lock that another thread holds"
  (reported); the other sets all pass.

## 22 Dec 2026 — release 25.0.5-riscos1.3 (port build 53)

- `java` and `javagl` are linked with **UnixLib 5.0.3.16** (libunixlib.a
  sha256 cbb03dcd…; the same code as the 5.0.3.16-rc1 build tested below).
  It brings 5.0.3.15's changes and fixes its fault handling; it also fixes
  two threads faulting at about the same time getting each other's
  registers, which older UnixLibs could do.
- `javaw` has the Filer start the program (JavawGo), so it works from a
  TaskWindow again with MWC 1.18.
- **Tested on the Pi 4 (MWC 1.18):** the core-0 and worker sets (below);
  JDKLink 41/41 at 0.44 ms a call; javaw from a TaskWindow.

## 22 Dec 2026 (evening) — javaw no longer starts a task from inside the TaskWindow

On the Pi with MWC 1.18 (22 Dec), a task started with WimpTask from inside
a TaskWindow broke that TaskWindow ("may have gone wrong"); `WimpTask Obey`
of a two-line Obey file did it too, so it isn't Java's. `javaw` now runs
the new `JavawGo`, which writes the command into
`<Wimp$ScrapDir>.OpenJDK.javaw<n>_go` (n 0 to 7) and has the Filer start
it (`Filer_Run`). Tested on the Pi: javaw from a TaskWindow opened
SwTest's window and the TaskWindow carried on.

**UnixLib 5.0.3.15 broke Java's fault handling** (Npe's 5,000-NPE loop and
Sof's repeated overflows ended in SIGSEGV at a pc near 0; build 52 with
5.0.3.14 passed). UnixLib found the cause (P161; fixed by P168, with P170
for two threads faulting together) and `java` and `javagl` are now linked
with **5.0.3.16-rc1**: on the Pi (MWC 1.18) the core-0 set (Hello, Bench,
Npe, Sof, Gc, Par, Proc, Fs, fonts, `-Xint` Npe) and the worker set
(`OpenJDK$MWC`: Par 2.56× on 4 threads) all pass. Build 53 waits for the
5.0.3.16 release; don't ship it with 5.0.3.15.

## 22 Dec 2026 — UnixLib 5.0.3.15 (port build 53)

`java` and `javagl` are relinked with UnixLib 5.0.3.15 (libunixlib.a
sha256 c33fc264…); the JDK's libraries, which take UnixLib from the
program, are unchanged. Among 5.0.3.15's changes: a thread busy inside
UnixLib can't keep the others waiting for up to a second on one core,
`sleep` in a Wimp task idles the core, a thread no longer sleeps holding
UnixLib's lock (which could stop the desktop), thread priorities with MWC
1.17 or later, fewer SWIs sent to core 0 for `getenv`, stat and open,
thread-safe `strtod` and printf floats, and the `lrint`/`rint`/`asprintf`
fixes. No source changes.

## 19 Dec 2026 (afternoon) — libjdklink 1.5: no second server; LinkServer can't block

GNU Octave found a desktop freeze on the ARMx6: with OpenJDKLink running
but `OpenJDK$LinkPort` unset, libjdklink started a second server, whose
LinkServer couldn't open the first one's `Link_out` ("Cannot open … for I/O
redirection — Press SPACE"), and that window stopped the desktop for 90 s.

- **libjdklink 1.5** never starts a second server while an OpenJDKLink task
  exists: it tries `OpenJDK$LinkPort`, then the port (and wake-up word) in
  `Link_status`, putting the variables back; after 15 s it fails with
  "Java's link server (OpenJDKLink) is running but isn't answering: quit
  it…". With a wait hook, `connect()` no longer blocks. `JDKLink$Trace`
  (a file name) writes a trace of the connecting steps.
- **LinkServer** writes to `Link<n>_out` and `Link<n>_err` (n 0–3), so a
  server's open files can never stop another starting.
- The server writes its wake-up word's address in `Link_status`, and a
  connection that never says HELLO in 30 s no longer keeps it from quitting.

## 19 Dec 2026 (afternoon) — libjdklink 1.4: caching (SDK only)

- **Classes by name and member IDs are cached** in libjdklink for the
  connection: a repeated FindClass, Get*MethodID or Get*FieldID, and
  DeleteLocalRef on a cached class, no longer cost a round trip. GNU
  Octave asks for its classes and methods on every call (about 25 round
  trips a `javaMethod`). `JDKLink$NoCache` turns it off. jdklinktest
  check 40 runs that pattern: on Linux 311 → 63 µs a call.

## 25.0.5-riscos1.2 (19 Dec 2026)

Port build 52. Programs with windows from a TaskWindow, RiscJAR's helper's
messages, and JDKLink 1.2.

- **Programs with windows in a TaskWindow** (reported on the ROOL forum):
  RISC OS doesn't let a program in a TaskWindow become a desktop task
  (Wimp_Initialise: "Window Manager is currently in use", &104), so they
  stopped with "RISC OS: Wimp_Initialise failed". There is now a **javaw**
  command, which starts java as a desktop task of its own (with WimpTask)
  and keeps what the program prints in `<Wimp$ScrapDir>.OpenJDK.javaw<n>_out`
  and `_err`; and java in a TaskWindow now says to use javaw or RiscJAR
  (**0063**). Any other start-up failure gives Wimp_Initialise's own error.
- **The zip carries RISC OS filetypes** in each entry's Acorn extra field
  (`port/tools/mkrozip.py`, riscos-mesa's tool). The zips of riscos1 and
  riscos1.1 only had `,xxx` in the names, so SparkFS unpacked every file as
  Data with its suffix kept, and !OpenJDK didn't work (found by GNU Octave's
  tests on the ARMx6).
- **DestroyJavaVM sends BYE without waiting for the reply** (libjdklink 1.3),
  so a program can sign off as it quits even when it no longer polls the
  Wimp; the server logs "clean".
- **RiscJAR 0.14** keeps its helper's messages (in
  `<Wimp$ScrapDir>.OpenJDK.RiscJAR.Helper_out` and `_err`), which went with
  its TaskWindow before.
- **0060**, a thread's stack guard zone isn't committed on RISC OS: Java
  sometimes stopped as it started with "insufficient memory … committing
  reserved memory".
- **Java details shows OpenJDKLink**: whether it's running, since when, the
  programs using it, how many requests and how long each took in Java, and
  its heap (from `<Wimp$ScrapDir>.OpenJDK.Link_status`, which the server
  writes). !OpenJDK's menu has **Quit OpenJDKLink** (shaded when it isn't
  running), which asks first while programs use it.
- **JDKLink 1.2** and its server (0061, 0062, **0064**): below. The SDK's
  **libjdklink 1.3** adds `jdklink_set_wait_hook2` (the hook is told how
  long the wait has lasted, so a desktop program can rest during long
  calls) and `jdklink_lost()` (GNU Octave asked for both). While every
  request being served is waiting (Thread.sleep, a dialog), the server's
  task rests (core 0: 97% → 9% during such a call); a request that computes
  still runs at full speed. libjdklink waits for a server that is still
  quitting before starting another, and passes
  `--enable-native-access=ALL-UNNAMED`.

Tested on the Pi 4: Swing from a TaskWindow (the new error) and with javaw
(the window opened); jdklinktest 40/40 (0.43 ms a call, a long call 4.8 s);
the server's log, quitting 30 s after the last program, and the quit
question (Cancel kept it, OK quit it and the program got
"Java's link server was quit").

## 18 Dec 2026 (night) — JDKLink 1.2: who's connected, a log, and quitting when unused (port build 51, not released)

From GNU Octave's handoff (the owner: "How do you kill the link? Should it log what apps are using it and when they sign off?").

- libjdklink 1.2 sends the program's name and task handle with HELLO
  (older servers ignore them), passes `OpenJDK$LinkLinger` to a server it
  starts, and when the server goes away `jdklink_error()` says so.
- The server keeps a list of the programs connected and logs connects and
  disconnects (clean or lost, with the number of requests) to
  `<Wimp$ScrapDir>.OpenJDK.Link_log`. It quits 2 minutes (or
  `OpenJDK$LinkLinger` seconds) after the last program goes, unsetting
  `OpenJDK$LinkPort` and `OpenJDK$LinkWord` if they're still its own.
- **0062 (launcher, libriscoswimp)**: Message_PreQuit: while programs are connected, the
  task asks "Java is in use by: … Quit Java anyway?" and objects on Cancel.
- `test/jdklinkhold.c` holds a connection, for testing these.

## 18 Dec 2026 (late) — JDKLink 1.1: the wait hook, and speed (port build 50, not released)

From GNU Octave's handoff: a desktop Octave took about 50 ms a JNI call, and
an idle OpenJDKLink kept core 0 at 97–99%.

- **libjdklink 1.1**: `jdklink_set_wait_hook` (Octave's patch): a desktop
  program's hook is called while libjdklink waits, and the socket is
  non-blocking. After each request libjdklink writes the server's wake-up
  word (`OpenJDK$LinkWord`).
- **0061 (launcher, libriscoswimp)**: a Java program's background poller can
  have a wake-up word. JDKLink's server claims one (RMA, never freed) and
  counts the requests it is serving; its task then sleeps in
  `Wimp_PollIdle` (up to 50 cs, or until the word is written) instead of
  polling every 20 ms, and after a wake-up stays in, yielding to the Java
  threads (`sched_yield`, not `usleep`, which rounds up to a centisecond)
  until the request has been served. While a request is still running it
  polls with no deadline, so a long call isn't slowed.
- Measured on the Pi 4 (mixed-linked, `jdklinktest`): a call 50.2 ms →
  0.445 ms from a desktop task, 0.30 ms from a TaskWindow; a 5 s call
  37.9 s with an earlier try at this → 4.9 s; an idle server costs about 2%
  of core 0 (a 3 s count loop in a TaskWindow: 7.30 million with no server,
  7.18 million with the idle server). 40/40 checks.

## 18 Dec 2026 (evening) — JDKLink's client, libjdklink (port build 49, not released)

- **libjdklink.so** (`port/jdklink`): JNI for a program that doesn't hold a
  Java VM, for GNU Octave first. `JNI_CreateJavaVM` connects to JDKLink's
  server, starting it (`!OpenJDK.LinkServer`, task OpenJDKLink) if
  `OpenJDK$LinkPort` doesn't answer; every JNI function is then a request
  over a loopback socket. Without !OpenJDK it returns `JNI_ERR`, and
  `jdklink_error()` says why. Native methods in the program
  (`RegisterNatives`) aren't called from Java yet.
- The server: ids for the same method or field are reused, and
  `ARRAY_INFO` (op 44) tells an array's type for `GetPrimitiveArrayCritical`.
  It ships as `!OpenJDK.lib.jdklink/jar`.
- `test/jdklinktest.c`: 39 checks of the JNI calls Octave makes, and more.
  All pass on Linux and on the Pi 4, mixed-linked, both with the server
  already running and with libjdklink starting it.
- **0060 (HotSpot):** a thread's stack guard zone isn't committed on RISC OS
  (the stack is UnixLib's memory already). Committing it is an mmap with
  MAP_FIXED, which fails when UnixLib took the stack from ARMEABISupport;
  then Java stopped as it started with "insufficient memory … committing
  reserved memory". Seen twice in four server starts on a busy Pi; with
  0060, every start worked.

## 25.0.5-riscos1.1 (18 Dec 2026)

Port build 48: 25.0.5-riscos1 with the ARMEABISupport module included.

ARMEABISupport 1.08 is included, in `!OpenJDK.Resources` (GCCSDK's build, MIT
licence). `Modules` loads it when the computer has none, or has an older one
that nothing is using yet. When !System has an older one (1.03, say),
double-clicking !OpenJDK offers to copy 1.08 over it (`SysUpdate`), keeping
the old one in `<Choices$Write>.OpenJDK`; Cancel isn't asked again for that
version.

Tested on the Pi with a 1.03 copy standing in for !System's (Continue: the
file became 1.08 and the old one went to Choices; Cancel: the file was left
and the question wasn't asked again), and with a loaded module in use that
was too old for a test copy of Modules: its own error, not "There are still
clients".

## 25.0.5-riscos1 (18 Dec 2026): the first release

Port build 47: OpenJDK 25.0.5 (jdk-25.0.5-ga) with patches 0001–0059,
RiscJAR 0.13, the User Guide, JOGL 2.5 and JNA's native library. Linked with
UnixLib 5.0.3.14; OpenGL needs riscos-mesa's !MesaLibs 20.3.5-30 or later.
Tested on a Raspberry Pi 4 (RISC OS 5.31) with MWC 1.06's worker cores off
and on. The entries below are the work leading to it.

## 18 Dec 2026 (afternoon) — package 47: Java checks its modules wherever it starts

- **`!OpenJDK.Modules`** (new Obey file) loads, or stops with a clear
  error naming, everything Java needs:
  - SharedUnixLibrary 1.16 or later;
  - ARMEABISupport **1.08** or later (before, any version passed);
  - **VFPSupport** (not checked before; in RISC OS 5's ROM);
  - PThreadTicker if installed;
  - !SharedLibs with ld-riscos/so/2 and the **SOManager** module (before,
    only the file was checked).
- `!OpenJDK.!Run`, the `java`/`javac`/... commands and the `!Run` of every
  application made by **RiscJAR 0.13** run it before Java starts. Before,
  only `!OpenJDK.!Run` checked anything, so starting a RiscJAR application
  or `java` first after the computer started relied on another program
  having loaded the modules.
- !Help, the README and the user guide list the minimum versions.

## 18 Dec 2026 (afternoon) — package 46: quitting a JOGL program under MWC (0059)

- **0059 (toolkit):** on Message_Quit, the windows are disposed of on the
  event thread (waiting at most 2 s) before Java exits. JOGL's GLCanvas then
  destroys its EGL context there, as it does when a window closes. Before,
  the shutdown hooks could close the EGL display while the event thread was
  still repainting. With MWC on, once in three quits after moving
  WorldWind's globe, the program printed "Error freeing OpenGL context ...
  error code 0x3008" (it still quit, exit code 0). With 0059, quits straight
  after moving and zooming the globe were clean, and SwingDemo still quits.
- **Tested on the Pi with MWC 1.06:** WorldWind made by RiscJAR 0.12
  (`!Globe2`), with MWC on. The globe draws, turns and zooms with 24 to 29
  Java threads on the worker cores, no thread faults, and quits cleanly.
- The User Guide's RiscJAR window, WorldWind, Info box and Java details
  pictures were retaken for port 46. The guide has a new picture of the
  start-up error box.

## 18 Dec 2026 — the heap fits the address space (0058), RiscJAR 0.12

Release testing with MesaLibs 20.3.5-30 found Logisim and WorldWind, both
made with `-Xmx384m`, failing to start: "Could not reserve enough space for
393216 KB object heap". There was plenty of free memory. The problem was
address space: about 25 dynamic areas left behind by video tests split it
up, so no 384 MB piece was left. Both start at 256 MB.

- **The launcher lowers `-Xmx` when there's no room for the heap (0058).**
  Before the VM starts, `java` tries the heap's reservation the way the VM
  makes it (an anonymous `PROT_NONE` mapping, plus 48 MB beside it for the
  code cache). If that fails, it tries 32 MB less each time down to 32 MB,
  uses the first size that fits, and says so on stderr. That covers an
  explicit `-Xmx` or `-XX:MaxHeapSize=` and the 256 MB default; `-Xms` is
  lowered to match. `-XX:MaxRAM...` turns it off, as does
  `OpenJDK$HeapFit 0`. On the fragmented Pi: `-Xmx1800m` ran with 352 MB,
  Logisim at `-Xmx384m` ran with 352 MB, and a second Java program running
  beside another (clipboard paste, default heap) ran with 192 MB, with MWC
  off and on. Before, each one stopped at once.
- RiscJAR's memory is at most 256 MB (Java's own default without `-Xmx`,
  since C1-only HotSpot takes a quarter of its 1 GB MaxRAM).
- If Java can't start, or the program stops with an error, the `!Run` RiscJAR
  makes now shows an error box naming the files in
  `<Wimp$ScrapDir>.OpenJDK`. Before, the application just didn't appear.
- OpenGL applications get `--enable-native-access=ALL-UNNAMED`, so JOGL's
  library loading no longer prints Java's restricted-method warnings.
- The user guide says to keep `-Xmx` at 256 MB or less, and explains the error.

## 17 Dec 2026 (evening) — performance

Benchmarks are `tests/Perf.java` (`cpu`, `start`, `repaint`, `overhead`).
Pi 4, MWC off, package 43 as the baseline.

### Busy programs no longer run at half speed (0056)

The toolkit's Wimp thread called Wimp_PollIdle with a delay whenever the
window had been quiet, and Java's other threads only run while the task is
paged in. A program computing in a quiet window got about half the CPU.
The Wimp thread now notices that other threads kept it from polling for
2 cs or more and polls without a delay; the desktop still gets a turn
every poll. `Perf overhead`, busy loop with a quiet window: 250-320 to
440-505 Mloops.

### With MWC (`OpenJDK$MWC 1`, `UnixLib$MWCFaults 1`)

| | MWC off | MWC on |
|---|---|---|
| `cpu` kernels (one thread) | fib27 2.4 ms, sort300k 75.5 ms | the same |
| `par`, 16 x fib(30), 1 / 2 / 4 threads | 164 / 169 / 172 ms | 161 / 81 / 63 ms (2.6x) |
| `overhead`, busy loop, quiet window | 532-560 Mloops | 468 Mloops (package 43 the same) |
| window updates done in 6 s (150 asked) | 100 | 147 |
| `start`, window up | 2.27 s | 2.49 s |

Java threads on the workers don't depend on the Wimp thread polling, so the
idle problem never affected MWC runs.

### RiscJAR 0.11: one copy at a time (18 Dec)

- An application made by RiscJAR checks whether it's already running
  (`!OpenJDK.TaskCheck`, from the Task Manager's list) and says
  "Name is already running" in place of the command window "Cannot open
  ..._out for I/O redirection" (RA-18). Tested on the Pi.
- RA-19 (the Filer's Get_Rectangle error) was the test harness: TestAgent
  runs Filer commands in callbacks inside the current task.

### User Guide

- `docs/guide/index.html` (+19 pictures): the OpenJDK and RiscJAR User
  Guide, in the house style of the Lumen, Groove, EDT and ReelEdit guides
  (Introduction, Parts I-V in 19 chapters, the Part of Tens, Appendix).
  Pictures from the Pi 4 (RISC OS 5.31), taken on a cleared desktop.
- Packaged as `!OpenJDK.Guide` (index/html &FAF, images.*/png &B60) and as
  `OpenJDK-User-Guide.zip`; ro-package.sh does both.
- "User guide" on !OpenJDK's and RiscJAR's icon bar menus (RiscJAR also
  gets Help). It checks the guide is there and that a browser has been
  seen. Checked in Iris on the Pi: the guide opens from the menu and its
  pictures load. (Iris also showed "Loading of file type 1000 not
  supported" once on opening; not looked into.)

### UnixLib 5.0.3.14

`bin.java` and `bin.javagl` linked with the released UnixLib 5.0.3.14
(libunixlib.a `4f15b171…`) are byte-for-byte the same as package 44's,
linked with rc16: the release changed only build stamps that aren't linked
in. Package 44 is therefore on 5.0.3.14 as it stands.

### RiscJAR 0.10: whole applications

- Takes a JAR or a Java application's directory (its JARs anywhere in it);
  more JARs can be dropped on its window (they go in the new
  application's Lib).
- A helper (`port/riscos/riscjar-helper`, `!RiscJAR.Helper/jar`, run with
  !OpenJDK in a TaskWindow) reads the main class from the manifest, finds
  the main JAR in a directory, notices JOGL, and finds the program's icon
  (a picture named icon/logo, in the directory or the JAR).
- Icons: the program's own, or a Sprite file or a PNG/JPEG/GIF/BMP dropped
  on the window, made into `!name` (34x34), `sm!name` (18x18) and
  `ic_name` (iconised windows), 32 bpp with a mask.
- Fields for the main class, Java options and arguments; an OpenGL option
  (javagl, !OpenJDK's JOGL first on the class path, a MesaLibs check).
- What Java is given goes in the new application's `Args` (java @Args),
  one item a line, so long class paths fit and can be edited.

### Logs in `<Wimp$ScrapDir>.OpenJDK`; RiscJAR in the package (0057)

- Crash reports (hs_err_pid) go to `<Wimp$ScrapDir>.OpenJDK` (UnixLib's
  `/tmp/OpenJDK`) instead of the current directory, which is often the
  disc's root. Tested with `tests/Bad.java` on the Pi.
- RiscJAR 0.04: programs it makes write `Name_out` and `Name_err` there;
  `!OpenJDK`'s "Java details" text goes there as `Info`.
- `!RiscJAR` ships beside `!OpenJDK` in the zip and is installed with it.
- `-Driscos.task=early`: a background program becomes a Wimp task as it
  starts, so the desktop runs on while the VM starts (for JDKLink's server).
- Launcher fix: an option with a separate value (`--add-exports M/P=X`,
  `--add-opens`, `--add-modules`, `-p` ...) stopped the conversion of later
  RISC OS paths, so `-cp SDFS::...` after it wasn't found.

### Older JNA versions (port/jna)

One libjnidispatch now serves JNA 5.0 to 5.13 (native 6.x) as well as 5.14
and later (7.x): when the asking jna.jar expects native 6.x, it is given the
version it expects. The JNI interface is the same apart from the varargs
fixed-argument count, which 7.x reads correctly from 6.x's flags. Tested on
the Pi with JNA 5.0.0, 5.13.0 and 5.15.0; the old library stopped 5.0.0
with "incompatible JNA native library".

### Window updates copy and plot only what changed (0056)

The copy from Java's image into the screen sprite compares as it copies,
and only the bounding box of the changed pixels is plotted. Nothing is
plotted at all when nothing changed (the "settle" copies after a burst).

### Class data sharing archive made once, not on every start

`!Run` used to start a TaskWindow running `-Xshare:dump` on every start.
`!RunImage` now does it only when `lib.server.classes/jsa` is missing or
older than `lib.modules`. Start-up with the archive: 2.9 s to a window
against 3.8 s without.

## 17 Dec 2026 — real applications, and behaving as RISC OS programs do

Tested with ImageJ 1.54u, Logisim-evolution 3.9.0 and Jython 2.7.4 on the Pi 4.
The issues they showed are in `docs/real-app-issues.md` (RA-1 to RA-12).

### Applications start and draw (0045, link scripts)

- librmi, libattach, libjdwp and libdt_socket are built and linked in. ImageJ
  starts an RMI registry, and hung (holding the desktop) without librmi.
- JDK 25 shapes text with `sun.font.HBShaper`, which needs the FFM native
  linker that this ARM32 port lacks. `SunLayoutEngine` now falls back to its
  JNI shaper (`-Dsun.font.layout.ffm` overrides). Logisim drew only its canvas.
- jdk.net is in the image (0046): SO_PEERCRED and IP_DONTFRAGMENT are reported
  as unsupported. libj2gss is left out (RISC OS has no GSS-API).

### As a RISC OS program (0048, 0049)

- Text for the Wimp (titles, menus, the clipboard, drops, file names, typing)
  is in the machine's alphabet: Latin1 with Acorn's extras in &80-&9F
  (quotes, dashes, bullet, ellipsis...), or UTF8. Emoji are left out of titles.
- Titles: a window without one gets the program's name; a modified document
  (Swing's `Window.documentModified`, or Logisim's floppy disc) ends " *".
- Message_PreQuit (desktop shut-down, Task Manager's Quit) and the icon bar's
  Quit close each window as its close icon would, so programs ask about
  unsaved work. Cancel stops the quit or the shut-down; otherwise the
  shut-down carries on (Ctrl-Shift-F12 to the sender). Message_Quit still
  quits at once.
- Swing menu bars are Wimp menus, opened with Menu over the window (as
  riscos-gtk does for GTK). Shortcuts show as RISC OS shows them (^S, ⇧^S).
  `-Driscos.menubar=window` keeps Swing's own bar. AWT menu bars of any size
  (ImageJ's has hundreds of items) open.
- Swing's text is anti-aliased, as the Font Manager's is.
- The launcher: an error that ends `main` before any window opens is shown in
  an error box; a program still running a second later without a window
  becomes a background Wimp task, so the desktop isn't held (Task Manager
  can quit it). The toolkit takes the task over if a window opens later.

### Fonts

- Without PackMan's FontConfig, UnixFont's TrueType fonts (DejaVu) are used
  too. Noto Emoji (monochrome, SIL OFL) is included in `lib/fonts` and is
  the fallback for emoji in Java's text. Homerton, Trinity and Corpus stay
  first for Java's logical fonts (fontconfig's `sans` as well as
  `sans-serif`). Java's record of the fonts is renewed when they change.

### java.awt.Desktop (0051)

- `Desktop.open` and `edit` open a file or directory as a double-click in
  the Filer would (Filer_Run). `browse` and `mail` pass the URI to the
  application that takes it through AcornURI (started first if it isn't
  running, as browsers do), or else the browser's `URLOpen_<scheme>` alias;
  a `file:` URI is opened as a file. Printing a file isn't supported.
  Checked on the Pi: a directory and a `file:` URI open Filer windows, and
  https://www.riscosopen.org/ opens in Iris (screenshot `desktop-browse-iris`).

### JNA (0055, port/jna)

- JNA 5.15's native part (libjnidispatch, with libffi) is built for RISC OS
  and linked into `bin.java`; `jna.boot.library.path` points at it, so a
  program's own jna.jar (5.15 or later) works: calls, structures, memory and
  callbacks. `Native.load("c")` finds UnixLib's functions in the program.
  Older JNA (5.14 and before) isn't supported yet.

### Printing, dragging out, clipboard pictures (0052-0054)

- **Printing** (`java.awt.print`, `javax.print`): Java prints on the printer
  !Printers has chosen. Each page is drawn into a 150 dpi picture
  (`-Driscos.print.dpi`) and printed through the printer driver as a sprite
  filling the printable area, so any RISC OS printer driver takes it. The
  paper is the driver's. While a page goes to the driver, the toolkit holds
  its polling and redraws (the driver captures all of the task's drawing).
  Checked on the Pi with the PDF (PostScript) printer: screenshot
  `java-print-test-page`.
- **Dragging out** (`java.awt.dnd`): the data's file icon follows the
  pointer; files are offered with DataLoad, text and pictures with DataSave
  then DataLoad (the PRM's protocol). A drop on Java's own window works too.
  Checked on the Pi: text dragged to a Filer window saved as TextFile, and
  into a text field in the same program (screenshots `drag-text-out-of-java`,
  `drag-drop-within-java`).
- **Clipboard pictures**: copying offers PNG, a sprite or JPEG, whichever
  the receiver asks for first; pasting takes text, PNG, a sprite or JPEG
  (`-Driscos.clipboard.types` changes the order). Checked on the Pi between
  two Java programs, through PNG and through a sprite.

### OpenGL

- A GLCanvas inside a ScrollPane is clipped to the viewport, in redraws and
  in swaps (EGL_KHR_swap_buffers_with_damage).
- JOGL no longer waits on the event thread while loading `JAWTUtil`: NASA
  WorldWind Java hung opening its window (RA-15). It now opens, downloads
  its maps and shows its globe with riscos-mesa 20.3.5-30test3 (RA-17).
- JOGL programs no longer crash as they exit (pc=0 in libEGL's thread
  clean-up, RA-16): fixed by UnixLib 5.0.3.14-rc16, which `bin.java` and
  `bin.javagl` are now linked with, and in riscos-mesa 20.3.5-30test2.

### On the icon bar (0050, !OpenJDK's !RunImage)

- Double-clicking !OpenJDK puts it on the icon bar, as RISC OS programs are:
  Info ⇒ (the Info box: name, purpose, author, licence, version), Java
  details... (version, VM, modules, class sharing, OpenGL, worker cores,
  fonts; RISC OS version, memory, screen, alphabet, SharedUnixLibrary,
  ARMEABISupport, SOManager, VFPSupport, !SharedLibs; Show as text and
  Licences... buttons), Licences..., Help, Quit. One copy. BBC BASIC
  (`port/riscos/OpenJDK-RunImage.bas`, numbered and given the port's version
  by ro-package.sh). The details window opens centred on the pointer when
  chosen from the menu, centred on the screen from the icon (Style Guide).
- A Java program's icon bar Info is now a RISC OS Info box ("About this
  program", as a submenu): Name, Purpose, Author and Version from its jar's
  manifest, and the Java it runs on.

### Start-up: class data sharing (0047)

- HotSpot is built with CDS. Double-clicking !OpenJDK makes the archive of
  OpenJDK's classes; RiscJAR 0.03 apps make their own archive in
  `<Choices$Write>.OpenJDK.CDS`. A small Swing program opens its window in
  3.2 s instead of 5.4 s on the Pi 4.

## 13 Dec 2026 — OpenGL: JOGL

### JOGL 2.5.0 (`port/jogl`)

- JOGL draws through riscos-mesa's EGL, and RISC3D decides where the GL calls
  go. Tested on the Pi 4: V3D 4.2 in hardware, GL 2.1 and GLES 3.1.
  JoglCube (a GLJPanel in a Swing window) runs at about 33 fps.
- Patches to gluegen and jogl:
  - RISC OS is treated as Linux;
  - pure EGL, with no X11 or JAWT;
  - desktop GL profiles use the EGL factory.
- `build-natives.sh` builds `libgluegen_rt`, `libjogl_mobile` and
  `libjogl_desktop`.
- `bin.javagl` (`javagl-link.sh`): crossdev's mixed `dlopen` can only open
  libraries loaded at start-up, so this launcher is linked with JOGL's and
  Mesa's libraries. Plain `java` doesn't load Mesa. Asked crossdev for a
  `dlopen` that can load new libraries.
- Known: libEGL crashes at exit, after the program has finished. Handed to
  MESA.

### GLCanvas and frame rate (0040–0042)

- JOGL's GLCanvas now draws straight into the Wimp window: an EGL surface in
  the window's work area, at the canvas's position.
- The AWT toolkit has a new `riscos.glview` desktop property for OpenGL
  libraries. It gives:
  - the canvas's place in the window;
  - the window lock, held around each swap;
  - plotting of GL surfaces in the toolkit's redraws and updates.
- **Adaptive polling:** for 10 cs after any drawing, the Wimp thread polls
  without an idle wait. While the Wimp thread waits, the whole task (every
  Java thread with it) is paged out, so animations ran only between polls.
  Idle programs keep the 2 cs wait. `-Driscos.awt.pollcs` sets that wait.
- JoglCube on the Pi 4, at 320x240 and asked for 60 fps:

  | | Before | After |
  |---|---|---|
  | GLJPanel | 33 fps | 49 fps |
  | GLCanvas | 23 fps | 42 fps |

  Any animating Java program on RISC OS gets the same benefit.
- **GLCanvas follows moves and resizes:** a new EGL surface is made each
  time the canvas moves or resizes. Tested by dragging the window half off
  the screen and back, and toggling it to full screen and back.
- **Fix (0043), for every AWT/Swing program:** a window resized by the Wimp
  (the size icon, toggle size) is now laid out again. Before, its contents
  kept their old size.

## 12 Dec 2026 — M5: windows, Swing and JAR applications

### The Java commands
- `java`, `javac`, `jar`, `jarsigner`, `keytool`, `serialver` and `rmiregistry` are
  set as `Alias$` commands when the Filer sees `!OpenJDK` (`!OpenJDK.Commands`).
  - Each sets the WimpSlot it needs and runs `bin.java` with that JDK tool's
    main class, as the JDK's launchers do.
  - They aren't set if another Java has been seen (`Java$Dir`), and a Java
    seen later replaces them.
  - The names have been sent to Packages for allocation.
  - Tested on the Pi in a TaskWindow: `java -version`, `javac -version`,
    `jar --version`, `keytool -help` and `serialver` all worked.
- **jshell**, Java's interactive prompt, is in the image and is a `jshell` command.
  - It uses `jdk.jshell` and the modules it needs; the image is 89 MB, up from 83 MB.
  - It runs what you type in its own VM (`--execution local`). Its usual
    second VM needs the JDWP debug agent, which isn't ported.
  - Tested on the Pi in a TaskWindow: variables, expressions, a method
    declared and called, and `/exit`. Six lines took 12 s, start-up included.

### AWT's own components and menus (0038)
- Programs that use AWT's own components now run. These are `Canvas`,
  `Panel`, `Label`, `Button`, `Checkbox` (with `CheckboxGroup`), `TextField`,
  `TextArea`, `List`, `Choice` and `Scrollbar`.
  - They draw into their window, clipped as native child windows would be,
    and the mouse goes to the component under it.
  - The widgets are drawn and worked by hidden Swing components in the
    RISC OS look, as Caciocavallo does.
  - A `Choice` opens a Wimp menu, with the current item ticked.
  - Plain AWT windows paint, and their default background is the Wimp's
    grey.
- Menus are Wimp menus, with submenus:
  - `PopupMenu.show`;
  - a Frame's `MenuBar`, opened with Menu over the window;
  - TrayIcon popup menus.
- Tested on the Pi with AwtDemo. Every component worked, including typing
  and Return in a TextField. So did the MenuBar's submenus, its
  CheckboxMenuItem and Quit, and the PopupMenu.
- **0039:**
  - **`ScrollPane`:** its scroll bars are in the RISC OS look, and its child
    scrolls and is clipped to the view.
  - **`FileDialog`:**
    - Saving uses a RISC OS save box: you drag the file's icon to a Filer
      window, or type a full name.
    - Opening uses a box you drop a file onto, or type its name into.
    - Java gets Unix paths, as on other systems.
    - The drag uses the Wimp's DataSave protocol from Java (`RSaveDrag`).
  - **Painting fix:** a container no longer paints over the AWT components
    inside it.
  - **Tested on the Pi with FileScrollDemo:**
    - scrolling with the arrows and in the tracks;
    - saving by dragging to a Filer window;
    - opening by dropping the saved file.

### Running Java applications
- **RiscJAR 0.02**: a "Command line program" option in the Save box, for
  JARs without windows. The application's `!Run` runs the program in a
  TaskWindow of its own, named after the application
  (`TaskWindow "…java -jar …" -name App -display -quit`). The program
  then has its own entry in the Task Manager, and its window shows its
  output and takes typed input. The task ends when the program does, and
  the output stays in the window. Quitting the task by name stops only
  that program (tested on the Pi with ConsoleDemo).
- **0037** icon bar icons:
  - Each Java program with windows has its own icon bar icon and Wimp
    task, named after the JAR (or `-Driscos.taskname`). One program can be
    quit from its icon or from the Task Manager without touching the others.
  - Select brings the program's windows to the front, or shows its hidden
    frames again. Menu gives Info (name, JAR, Java version) and Quit.
  - The sprite is `!<taskname>` (RiscJAR's applications have one), else
    `!openjdk`. `-Driscos.iconbar=false` turns the icon off.
  - `java.awt.SystemTray` is supported: each `TrayIcon` is an icon bar icon
    showing its own image. Select fires its action, Menu shows its
    `PopupMenu` as a Wimp menu (ticks, greyed items, separators), and
    interactive help shows its tooltip. While a program has TrayIcons, its
    own icon is left out.
  - Tested on the Pi: a RiscJAR-made `!SwingDemo4` (icon, menu, Info,
    Select, Quit) and TrayDemo (icon, menu items, action, Quit).
- **0036** launcher: `<Var>` system variables in `-jar` and `-cp` paths are
  expanded, because Obey passes them through unexpanded. RiscJAR's
  launchers now run from a double-click (tested on the Pi).
- **RiscJAR 0.01** (`port/riscos/!RiscJAR`, BBC BASIC). Drop a `.jar` file
  onto its icon bar icon and drag the application out of the Save box. It
  builds a `!App` with `!Boot`, `!Run`, `!Sprites` and the JAR inside. Its
  `!Run` runs `<OpenJDK$Dir>.bin.java -jar`, with the memory you set and the
  task name, and sends output to `<Wimp$ScrapDir>`. The Save box sets the name
  and the memory (MB). The menu has Info and Quit.
- **0035** launcher: RISC OS paths after `-jar` and `-cp` (`;`-separated) are
  turned into Unix paths, so `java -jar SDFS::Disc.$.Apps.!Foo.Foo/jar`
  works from Obey files.
- `!OpenJDK`'s `!Sprites` gains `ic_openjdk` (the sprite for iconised windows).

### The AWT/Swing toolkit (`sun.awt.riscos`, `libriscoswimp`)
- **0034**:
  - The clipboard works in both directions with other tasks (Wimp
    ClaimEntity, DataRequest, DataSave/DataLoad through `<Wimp$Scrap>`).
  - Files can be dropped from the Filer (DataLoad) and from other
    applications (DataSave) into Swing `TransferHandler`s, as
    `javaFileListFlavor`.
  - The pointer follows the Swing cursor (text, hand, the resize
    shapes, crosshair and move, using the Wimp's `ptr_` sprites).
  - Iconised windows reply to Message_WindowInfo with the window title and
    an `ic_` sprite (`-Driscos.sprite=`).
- **0033**:
  - Slab buttons, and opaque scroll bar strips composed from the Wimp tool
    sprites.
  - Message_Quit is handled off the Wimp thread, which fixes a desktop
    freeze when quitting a busy Java task.
  - Tracing of presses and releases.
- **0032**: a RISC OS look and feel, the default on the desktop: the Wimp
  palette, scroll bars drawn with the Wimp's own tool sprites, toggles and
  radio icons. Windows have no Wimp scroll bars; Swing draws its own.
- **0029–0031**: Wimp scroll bars that drove Swing scroll panes. These were
  replaced by 0032.
- **0028**: settling copies after drawing. This fixes the blank Swing window
  when running on the MWC worker cores.
- **0027**: MWC's forward word is used as the Wimp thread's poll word.
- **0026**: the Wimp thread is created on the launcher's core-0 thread. This
  fixes a hang on the MWC big lock, so windowed programs now work with
  `OpenJDK$MWC`.
- **0025**: menus, dialogs, popups, double clicks, several windows and close
  icons.
- **0024**: Swing runs on the RISC OS toolkit.
- **0023**: the AWT toolkit on the Wimp. Each Java GUI program is a Wimp
  task. `port/awt` builds `libriscoswimp` from the JDK tree.
- **M5 stage 1**: Java2D drawing into a RISC OS Wimp window.
- Test programs SwingDemo to SwingDemo4, plus clipboard testers ClipFetch
  and ClipServe in BASIC.

### Packaging and names
- `!OpenJDK` application: `!Boot`, `!Run`, `!Help` and `!Sprites` (an
  original design). `ro-package.sh` builds the zip, which now includes
  `!RiscJAR`.
- **0022**: the names are `OpenJDK$MWC` and `OpenJDK$Path`, not `Java$…`.
- Fonts:
  - fontconfig's set-up runs on the core-0 thread;
  - its cache is kept in `Choices:OpenJDK.FontCache`, which takes about 9 s
    on the first run and about 20 ms after that.

## 11 Dec 2026 — modules, desktop features, mixed linking

- **0021**: a mixed-linked build (conf `riscos-mixed`; `ro-configure-mixed.sh`,
  `ro-mixed-cc`, `ro-mixed-link.sh`). `bin/java` plus `lib/*.so` shared
  libraries.
- **0019–0020**: java.desktop, headless:
  - Java2D, ImageIO, the desktop's fonts through fontconfig;
  - Java Sound through UnixLib's `/dev/dsp` (SharedSoundBuffer).
  - OpenJDK licence files, and the RISC OS port copyright in the headers.
- **0018**: java.prefs, java.management, jdk.management and java.rmi, for 23
  modules.
- 18 modules: HTTPS and HTTP/2 (java.net.http), XML, logging, zipfs,
  httpserver, javac on the Pi. `ro-image.sh` takes a module list.
- **0017**: networking (NetworkInterface, a poll-based NIO Selector, no
  blocking socket calls).
- **0016**: ProcessBuilder with a bare command name (alias, module command,
  `Run$Path`).
- First published version, with patches 0001–0015:
  - configure for `arm-riscos-gnueabihf`;
  - HotSpot ARM32 with the C1 JIT and Serial GC;
  - the launcher;
  - explicit null checks, because page 0 is readable;
  - UnixLib signal handlers and stack guard pages;
  - MWC support: Java threads on the Pi's worker cores, opt-in;
  - exec checks and fixes from code review.
