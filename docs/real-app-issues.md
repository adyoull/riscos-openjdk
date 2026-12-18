# OpenJDK on RISC OS: issues found running real applications

Started 17 Dec 2026. Apps tested on the Pi (RISC OS 5, MWC, `!OpenJDK` bundle -40
plus the g93/g95 test files):

| App | Version | Source | Result |
|---|---|---|---|
| ImageJ | 1.54u | built from github.com/imagej/ImageJ (source/target 1.8) | Runs: macros, image window, Results table, pop-up menus, quit. Main-window menu bar doesn't open (RA-6). |
| Logisim-evolution | 3.9.0 | GitHub release jar | Runs with the 0045/0046 fixes: full UI, gates placed through the UI. |
| Jython | 2.7.4 | GitHub release jar | Script run OK (about 9 s, correct output). |
| JOGL demo (javagl) | 2.5 port | ours | Runs about 38 fps with MesaLibs 20.3.5-29; clean exit. |

Status: **open**, **fixed** (with the patch that fixed it), **note**. All found on 17 Dec were worked on the same day; see below.

## RA-1 Missing JDK native libraries: librmi, libattach, libjdwp, libdt_socket

- **Status:** fixed (17 Dec; link scripts, bundle -41). Was: fixed (uncommitted). Built by `make CONF=riscos-mixed <module>-libs`, linked as
  NEEDED into `bin.java`. They are on the Pi in `Test.OpenJDK` only, not in bundle -40.
- **Seen in:** ImageJ. It starts an RMI registry for single-instance mode, and got
  `UnsatisfiedLinkError: no rmi`.
- **Why it mattered:** see RA-2. The app hung and held the desktop.
- **To do:**
  - commit the link-script change;
  - rebuild the image and package it (bundle -41);
  - add a start-up test that `System.loadLibrary`s every library shipped in `lib/`.

## RA-2 A Java program run from Obey holds the whole desktop until its first Wimp_Initialise

- **Status:** fixed (17 Dec, 0048). Tested with `Stop.jar`: error box "Stop stopped: java.lang.IllegalStateException...", then a background task "Stop" that Message_Quit ends (screenshot `error-box-before-window`).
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

- **Status:** fixed (0045). Verified with Logisim on 17 Dec (g95 `fontpatch.jar`).
- **Seen in:** Logisim. `ExceptionInInitializerError` in `HBShaper` ("Platform does not support
  native linker"). Every `TextLayout`/complex-text path failed, so only the canvas painted.
- **Fix:** `SunLayoutEngine` checks `Linker.nativeLinker()` once and falls back to the JNI
  `shape` when that throws `UnsupportedOperationException`. `-Dsun.font.layout.ffm=true|false` overrides.
- **Also worth checking:** any other JDK 25 code that assumes FFM (grep for `java.lang.foreign`
  in `java.desktop` and `java.base` users).

## RA-4 Window titles and Wimp strings passed as UTF-8

- **Status:** fixed (0049). Verified: the Logisim title now shows "·".
- **Before:** "main of Untitled Â· Logisim-evolution".
- **Fix:** `riscos_latin1.h`, used at all 11 `GetStringUTFChars` sites in `riscos_wimp.c`,
  `riscos_iconbar.c` and `riscos_xfer.c`.
- **Left over (fixed 17 Dec, 0049):** characters above U+00FF became `?`. Logisim's unsaved-file marker
  shows as `??` at the start of the title.
- **Better:**
  - map to the current RISC OS alphabet (`OS_Byte 71`/Territory) and fold common symbols
    (bullet, dashes, quotes, ellipsis) into Latin-1 look-alikes;
  - pass UTF-8 through when the Wimp alphabet is UTF-8.

## RA-5 Message_Quit / icon-bar Quit lose unsaved work; Message_PreQuit is not handled

- **Status:** fixed (0049). Tested: PreQuit (as Task Manager sends it) to Logisim with a modified circuit: objected, Logisim asked "What should happen to your unsaved changes", Cancel kept it running, Discard quit it. ImageJ quit from its icon bar menu. (Restarting a whole desktop shut-down wasn't tried: it would shut the Pi down.)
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

- **Status:** fixed (0049). Cause: ImageJ's menu tree has more than 512 items and 64 menus, the old limits of the Wimp layer, which then opened nothing. Limits now 8192 and 1024 (screenshot `imagej-wimp-menu`). The first trace's missing click was a menu being closed by it.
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

- **Status:** fixed (0046); jdk.net is in the image and loads (Net.jar: NET OK).
- **Detail:** `make CONF=riscos-mixed jdk.net-libs` failed, because UnixLib has no
  `SO_PEERCRED`/`getsockopt` peer credentials.
- **Fix:** guard with `#ifdef SO_PEERCRED` and throw `UnsupportedOperationException`, as on
  other platforms without it.

## RA-8 `libj2gss.so` excluded from the java link

- **Status:** done: documented in `!Help` ("Not yet").
- **Detail:** it builds, but `dlopen`s the system GSS library at run time, which RISC OS
  doesn't have. It is now excluded in `ro-mixed-link.sh` and `javagl-link.sh`.
- **Kerberos/GSS:** unsupported. Say so in `!Help`.

## RA-9 Slow start-up of large apps

- **Status:** improved (0047, RiscJAR 0.03): HotSpot built with CDS. Titles (small Swing program): 5.2 s → 4.5 s with the base archive, 3.2–3.4 s with its own dynamic archive. Larger apps still take long (Logisim ~2 min); more to do (font set-up, class loading from SD).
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

- **Status:** fixed (0049 + JOGL patch): the toolkit plots only the visible part in redraws, and JOGL swaps with EGL_KHR_swap_buffers_with_damage (screenshot `jogl-glcanvas-in-scrollpane`).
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

## RA-13 Swing text not anti-aliased; Homerton lost to DejaVu; no emoji (17 Dec, owner: "Fonts look poor")

- **Status:** fixed (0049, riscos_fcglue.c).
- **Causes:** the toolkit gave Swing no desktop text hints, so text was
  drawn without anti-aliasing; Java asks fontconfig for `sans`, which only
  had a rule as `sans-serif`; Java kept its record of fontconfig's answers
  (`~/.java/fonts/.../fcinfo-*`) because FileCore doesn't re-date folders.
- **Now:** anti-aliased text; Homerton/Trinity/Corpus first; DejaVu
  (UnixFont) and Noto Emoji (bundled, monochrome) as fallbacks; the record
  is renewed when the fonts change. Screenshot `text-fonts-emoji`.
- **Not done:** colour emoji. JDK 25's FreeType scaler has no colour glyphs
  (no FT_LOAD_COLOR, bundled FreeType without PNG).

## RA-14 Swing menu bars drawn in the window (17 Dec, owner: "as native to RISC OS as possible")

- **Status:** fixed (0049): JMenuBar → Wimp menu on Menu, as riscos-gtk does.
  Screenshot `logisim-wimp-menu`.

## RA-15 NASA WorldWind Java hangs while opening its window (17 Dec)

- **Status:** fixed in JOGL (jogl-riscos.patch, `JAWTUtil.<clinit>`).
- **Cause:** the main thread holds the AWT tree lock in `pack()` when JOGL's
  `JAWTUtil` loads, and its static initializer did `invokeAndWait` on the
  event thread, which was waiting for the same lock.
- **Now:** WorldWind opens: layer panel, status bar and "Downloading" all update.
- **Still open:** the globe area stays black (RA-17).

## RA-16 Every JOGL program crashes at exit (pc=0 in a native thread) (17 Dec)

- **Status:** fixed: UnixLib 5.0.3.14-rc16 (key destructors as POSIX has
  them), linked in from 17 Dec, and riscos-mesa 20.3.5-30test2 (libEGL makes
  no GL call at thread exit). Each fixes it on its own; both checked on the Pi.
- **Seen:** `SIGSEGV at pc=0x00000000`, "Current thread is native thread", after
  JoglCube prints "disposed"; also when WorldWind quits.
- **Cause:** libEGL's per-thread `pthread_key` destructor (0x158b8 in
  30test1) calls `glFlush` for a context JOGL has already destroyed, through
  a dispatch entry that is 0.
- **History:** in every javagl run since 13 Dec 11:28. It was missed because
  the tests only looked at the fps line. Not caused by any OpenJDK change
  (bisected: launcher, toolkit, CDS, fonts, JOGL all ruled out).

## RA-17 WorldWind globe is black (17 Dec)

- **Status:** fixed in riscos-mesa 20.3.5-30test3 (libEGL keeps the frame
  in the sprite once another thread replots it). Checked on the Pi 17 Dec:
  WorldWind's globe shows (screenshot `nasa-worldwind`).
- **Cause:** the frames are right, but on the Pi 4 the GPU presents them
  straight to the screen, leaving the surface's sprite empty. Java's Wimp
  thread redraws the window and calls `eglPlotSurfaceRISCOS`, and the context
  isn't current on that thread, so libEGL plots the empty sprite: black.
  JoglCube hides it by swapping 40 times a second.
- **Workaround:** `Set EGL$Present 0` shows the whole globe (screenshot
  `worldwind-globe-egl-present-0-fullscreen`), but slows other GL programs.
- **Also seen:** WorldWind logs "The operating system this program is running on is
  not recognized." (`AbstractFileStore`, from `Configuration.isXxxOS()`).

## Iris: "Loading of file type 1000 not supported" (18 Dec)

- **Not OpenJDK's:** Iris shows it when started by opening an HTML file, for a one-line page too (`Test.Apps.guide.plain`). The page itself loads.

## RA-18 A second copy of a RiscJAR application fails to start (17 Dec)

- **Status:** fixed 18 Dec (RiscJAR 0.11, !OpenJDK.TaskCheck). A made `!Run` runs `BASIC -quit <OpenJDK$Dir>.TaskCheck Name`, which sets `OpenJDK$Running` from TaskManager_EnumerateTasks; if it's 1, the `!Run` stops with "Name is already running". Tested on the Pi: `!Globe` double-clicked while running gives that box and the first copy runs on. TaskCheck has line numbers, because BASIC prints "Program renumbered" (a command window) for a text program without them.
- **Seen:** `!Globe` (made by RiscJAR 0.10) double-clicked while it was already running: a command window "Cannot open <Wimp$ScrapDir>.OpenJDK.Globe_out for I/O redirection / Press SPACE". The running copy holds its output file open.
- **Ideas:** the made `!Run` checks for its task first (as RISC OS applications usually do, so a second double-click does nothing or brings the first to the front), or the output names carry a number. Written up in the User Guide's problems chapter meanwhile.

## RA-19 "Filer may have gone wrong: Get_Rectangle not called correctly" as a javagl application started (17 Dec)

- **Status:** closed 18 Dec: the test harness, not OpenJDK. TestAgent runs each command in a callback "inside whatever task is current" (its README). A `Filer_CloseDir` or `Filer_Run` run that way while the Filer is in its redraw loop changes the Filer's windows under it, and the Wimp then faults the Filer's next Wimp_GetRectangle. OpenJDK's launcher makes no redraw calls before its task exists (only Wimp_ReadSysInfo, ReportError, Initialise, PollIdle and CloseDown). Run Filer commands from TestAgent one at a time, with a pause.
- **Seen:** one TestAgent batch quit RiscJAR (Message_Quit), closed two Filer windows (`Filer_CloseDir`) and started `!Globe` (javagl) by Filer_Run, with no pause between. The Filer stopped with Wimp error "Get_Rectangle not called correctly". Continue recovered it, and `!Globe` had started and ran normally. The same steps one at a time, and earlier runs of `!WorldWind`, gave no error.
- **To look at:** a Java program runs inside the Filer's Wimp_StartTask until its own Wimp_Initialise. If anything in the launcher, the toolkit or JOGL makes a Wimp redraw call (Wimp_UpdateWindow / Wimp_GetRectangle) before that, the Wimp counts it as the Filer's. Check the order at start-up (RISCOS_JAVA_DEBUG, and a trace of Wimp SWIs before the task exists). It may instead be a Filer race in the quick batch.
