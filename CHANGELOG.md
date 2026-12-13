# Changelog

OpenJDK 25 for RISC OS (jdk25u, tag `jdk-25.0.5-ga`). The JDK changes are the
patches in `patches/` (applied with `git am` on the tag). Newest first.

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
