# OpenJDK on RISC OS: issues found running real applications

Started 17 Dec 2026. Apps tested on the Pi (RISC OS 5, MWC, `!OpenJDK` bundle -40
plus the g93/g95 test files):

| App | Version | Source | Result |
|---|---|---|---|
| ImageJ | 1.54u | built from github.com/imagej/ImageJ (source/target 1.8) | Runs: macros, image window, Results table, pop-up menus, quit. Main-window menu bar doesn't open (RA-6). |
| Logisim-evolution | 3.9.0 | GitHub release jar | Runs with the 0045/0046 fixes: full UI, gates placed through the UI. |
| Jython | 2.7.4 | GitHub release jar | Script run OK (about 9 s, correct output). |
| JOGL demo (javagl) | 2.5 port | ours | Runs about 38 fps with MesaLibs 20.3.5-29; clean exit. |

Status: **open**, **fixed (uncommitted)**, **fixed** (in a released bundle), **note**.

## RA-1 Missing JDK native libraries: librmi, libattach, libjdwp, libdt_socket

- **Status:** fixed (uncommitted). Built by `make CONF=riscos-mixed <module>-libs`, linked as
  NEEDED into `bin.java`. They are on the Pi in `Test.OpenJDK` only, not in bundle -40.
- **Seen in:** ImageJ. It starts an RMI registry for single-instance mode, and got
  `UnsatisfiedLinkError: no rmi`.
- **Why it mattered:** see RA-2. The app hung and held the desktop.
- **To do:**
  - commit the link-script change;
  - rebuild the image and package it (bundle -41);
  - add a start-up test that `System.loadLibrary`s every library shipped in `lib/`.

## RA-2 A Java program run from Obey holds the whole desktop until its first Wimp_Initialise

- **Status:** open.
- **Seen in:** ImageJ.
  1. The exception in RA-1 happened before any window opened.
  2. Non-daemon RMI threads kept the JVM alive.
  3. The Filer's task never got control back, so the desktop was frozen until the process was killed.
- **Ideas:**
  - Call `Wimp_Initialise` (or at least poll) early in the launcher, e.g. a `-Driscos.wimp.early=true`
    default for desktop apps run by `!Run`.
  - Or a watchdog that reports if the JVM hasn't polled within N seconds of start-up.
  - At minimum, document that `-jar` apps should be launched via a TaskWindow or a `!Run`
    that doesn't sit in the Filer's task.

## RA-3 JDK 25 text shaping uses FFM (`sun.font.HBShaper`), which the ARM32 port doesn't support

- **Status:** fixed (uncommitted, patch 0045 to come). Verified with Logisim on 17 Dec (g95 `fontpatch.jar`).
- **Seen in:** Logisim. `ExceptionInInitializerError` in `HBShaper` ("Platform does not support
  native linker"). Every `TextLayout`/complex-text path failed, so only the canvas painted.
- **Fix:** `SunLayoutEngine` checks `Linker.nativeLinker()` once and falls back to the JNI
  `shape` when that throws `UnsupportedOperationException`. `-Dsun.font.layout.ffm=true|false` overrides.
- **Also worth checking:** any other JDK 25 code that assumes FFM (grep for `java.lang.foreign`
  in `java.desktop` and `java.base` users).

## RA-4 Window titles and Wimp strings passed as UTF-8

- **Status:** fixed (uncommitted, patch 0046 to come). Verified: the Logisim title now shows "·".
- **Before:** "main of Untitled Â· Logisim-evolution".
- **Fix:** `riscos_latin1.h`, used at all 11 `GetStringUTFChars` sites in `riscos_wimp.c`,
  `riscos_iconbar.c` and `riscos_xfer.c`.
- **Left over (open):** characters above U+00FF become `?`. Logisim's unsaved-file marker
  shows as `??` at the start of the title.
- **Better:**
  - map to the current RISC OS alphabet (`OS_Byte 71`/Territory) and fold common symbols
    (bullet, dashes, quotes, ellipsis) into Latin-1 look-alikes;
  - pass UTF-8 through when the Wimp alphabet is UTF-8.

## RA-5 Message_Quit / icon-bar Quit lose unsaved work; Message_PreQuit is not handled

- **Status:** open.
- **Seen in:** Logisim with an unsaved, modified circuit. It quit at once with no "Save
  changes?" prompt. stderr was empty, so the exit itself was clean.
- **Code:** `RToolkit` (Message_Quit) calls `Runtime.exit(0)` on a new thread. `RIconBar` Quit does the same.
- **Fix:**
  - **Message_PreQuit (8):** acknowledge it (to object to the shutdown), then post
    `WINDOW_CLOSING` to each visible top-level frame. If the app closes them all and exits,
    restart the shutdown with the PreQuit's flags (Wimp_ProcessKey Ctrl-Shift-F12 for a
    desktop shutdown, as per the PRM).
  - **Icon-bar Quit:** post `WINDOW_CLOSING` to the frames rather than exiting. Exit only
    if the app has no frames.
  - **Message_Quit:** must exit unconditionally (PRM). Keep as is.

## RA-6 ImageJ: main-window menu bar never opens

- **Status:** open.
- **Seen in:** ImageJ 1.54u. Clicks on File/Edit/… in the main window's MenuBar do nothing.
  The Results and image pop-up menus do work as Wimp menus.
- **Evidence:** the `-Driscos.awt.trace` (trIJ3) log shows no mouse press logged for those
  clicks, so they don't reach `routeMouse`.
- **Suspects:**
  - ImageJ's main window is an AWT `Frame` with a `MenuBar` plus a toolbar `Canvas` filling
    the top. The menu-bar strip might be covered by the canvas's icon/Wimp area, or be
    mis-sized after `wimpMoved` (0043).
  - Logisim's Swing JMenuBar works, so this is specific to the heavyweight AWT `MenuBar` path.

## RA-7 `jdk.net` doesn't build (no SO_PEERCRED)

- **Status:** open (low).
- **Detail:** `make CONF=riscos-mixed jdk.net-libs` fails, because UnixLib has no
  `SO_PEERCRED`/`getsockopt` peer credentials.
- **Fix:** guard with `#ifdef SO_PEERCRED` and throw `UnsupportedOperationException`, as on
  other platforms without it.

## RA-8 `libj2gss.so` excluded from the java link

- **Status:** note.
- **Detail:** it builds, but `dlopen`s the system GSS library at run time, which RISC OS
  doesn't have. It is now excluded in `ro-mixed-link.sh` and `javagl-link.sh`.
- **Kerberos/GSS:** unsupported. Say so in `!Help`.

## RA-9 Slow start-up of large apps

- **Status:** open (performance).
- **Timings:**
  - ImageJ takes about 70 s to its first window;
  - Logisim about 2 min (screenshot taken at 140 s, fully up);
  - Jython 2.7.4 about 9 s for a trivial script.
- **Ideas:**
  - a CDS archive (`-Xshare:dump`) in the bundle;
  - check C1 compile-thread count on 4 cores;
  - `-XX:TieredStopAtLevel=1` is already implied;
  - profile class loading from SDFS (jar on the Pi's SD card).

## RA-10 javagl needs WimpSlot 8000K

- **Status:** fixed (bundle -40 `!Help`/README).
- **Detail:** with 4000K, javagl fails "Insufficient memory for application" under MesaLibs
  29. Each program gets its own copy of the shared libraries' data inside its WimpSlot.
- **Idea:** have the launcher compute the slot from the NEEDED libraries' data sizes.

## RA-11 GLCanvas inside a ScrollPane isn't clipped

- **Status:** open (known).
- **Detail:** the GL surface is a work-area surface of the whole window, so it draws over
  scroll bars and neighbours.

## RA-12 Run-time crash after 4 days' uptime (`__riscosify` stack probe in UnixLib start-up)

- **Status:** note. Gone after restart, not reproduced.
- **Detail:** plain `java -version` crashed during UnixLib start-up. Possibly memory
  fragmentation or a leaked dynamic area from earlier test runs.
- **If seen again:** capture `*ShowRegs`, `*Where`, `*DynamicAreas`/`*Memory`, and send it to the UnixLib handoff.

## How to add to this log

Give each new issue a number (RA-n) and record:
- the app and its version;
- what was seen;
- the evidence (trace or stderr file, screenshot name);
- the status.

Screenshots are in `OpenJDK/screenshots/` on HIKVISION.
