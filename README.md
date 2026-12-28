# OpenJDK 25 for RISC OS

A port of OpenJDK (jdk25u, tag `jdk-25.0.5-ga`) to RISC OS on ARM: HotSpot
ARM32 with the C1 JIT and Serial GC, against UnixLib. It is packaged as the
desktop application **`!OpenJDK`** (mixed-linked: a small `bin.java` plus
shared libraries), with an **AWT/Swing toolkit on the Wimp**, OpenGL through
JOGL and riscos-mesa, and `!RiscJAR` to make double-clickable applications
from jar files. On a Raspberry Pi 4 with Multicore's MWC module, Java
threads can run on the worker cores. What changed, newest first, is in
`CHANGELOG.md`; problems found running real applications are in
`docs/real-app-issues.md`.

**Release 25.0.5-riscos1.4 (26 Dec 2026, port build 56).** Download it from this repository's Releases page; `!OpenJDK.!Help` and the User Guide inside it explain installing and using it.

**Desktop.** Swing and AWT programs open
ordinary Wimp windows (toolkit `sun.awt.riscos`, natives in
`libriscoswimp`), with a RISC OS look and feel. They behave as RISC OS
programs do: Swing menu bars become Wimp menus on Menu; the clipboard works both ways and files
can be dropped onto windows; `Desktop.open`/`browse` hand files and links
to the Filer and the browser; programs print through !Printers' driver;
dragging out and pictures on the clipboard work; titles end in " *" when a
document is modified; PreQuit (desktop shutdown) asks about unsaved work;
text is in the machine's alphabet; text is anti-aliased in the desktop's
fonts (Homerton, Trinity, Corpus) with DejaVu and a bundled Noto Emoji as
fallbacks. A program that has no window of its own gets an icon bar entry
with an Info box and Quit, as SDL programs do. Class data sharing (CDS)
cuts start-up by about a third. Tested with ImageJ, Logisim-evolution,
Jython and NASA WorldWind Java (its 3D globe needs riscos-mesa
!MesaLibs 20.3.5-30 or later).

**OpenGL.** `bin.javagl` is java linked with JOGL (`lib.jogl`), drawing
through riscos-mesa's EGL (`!MesaLibs`) on the Pi 4's V3D. A GLCanvas in a
window or a ScrollPane works (JoglCube about 39 fps).

Status of the core platform (11 Dec 2026, UnixLib 5.0.3.14-rc1, MWC 0.46c,
Pi 4), headless:

| | core 0 | worker cores (`OpenJDK$MWC 1`) |
|---|---|---|
| `java -version`, Hello | ok | ok |
| C1 JIT (Bench: fib(27) about 51 ms warm) | ok | ok |
| NullPointerException, all 24 cases, interpreter and C1 | ok | ok |
| StackOverflowError, 20 threads | ok | ok |
| GC | ok | ok |
| Threads (Par: 2.6x with 4 threads) | - | ok |
| ProcessBuilder (vfork, pipes, exit codes) | ok | ok (vfork runs on a core-0 helper thread) |
| ProcessBuilder with a bare name (alias, module command, Run$Path; missing gives IOException) | ok | ok |
| Files, DirectoryStream, FileStore | ok | ok |
| Method handles, AbstractMethodError via itable | ok | ok |
| NetworkInterface (IPv4, flags, MTU) | ok | ok |
| TCP, UDP, read timeouts, close() waking a blocked accept | ok | ok |
| NIO Selector (poll based) | ok | ok |
| DNS and HTTP to the internet | ok | ok |
| HTTPS (TLS 1.3, HTTP/2) with java.net.http and HttpsURLConnection | ok | ok |
| java.logging, java.xml (DOM, XPath, transform), java.sql, jdk.charsets | ok | ok |
| jdk.zipfs, jdk.httpserver, JNDI DNS (jdk.naming.dns) | ok | ok |
| javac on the Pi (`javax.tools`, about 3 s for a small class) | ok | ok |
| java.prefs (store under `java.util.prefs.userRoot`), java.rmi on loopback | ok | ok |
| java.lang.management and com.sun.management beans (memory, threads, GC, OS) | ok | ok |
| Java2D into images (shapes, gradients, alpha, transforms), PNG/JPEG, colour conversion | ok | not yet run |
| Fonts: the desktop's own (Homerton, Trinity, Corpus... 39 families) through fontconfig | ok | not yet run |
| Java Sound: SourceDataLine and Clip through /dev/dsp (SharedSoundBuffer), real time | ok | not yet run |

Modules in the image: java.base, java.logging, java.xml, java.net.http,
java.naming, java.sql, java.transaction.xa, java.scripting, java.compiler,
jdk.compiler, jdk.internal.opt, jdk.zipfs, jdk.charsets, jdk.unsupported,
jdk.httpserver, jdk.jartool, java.security.sasl, jdk.naming.dns, java.prefs,
java.management, jdk.management, java.rmi, java.management.rmi (61 MB
`lib/modules`). The natives of java.prefs, java.management, jdk.management
and java.rmi are linked into `bin.java` (`make <module>-static-libs` before
`static-launcher-only`). That list is the static (headless) build's. The
packaged mixed build's image has 34 modules: those plus java.desktop (with
the Wimp toolkit), jdk.net, java.datatransfer, the RMI and debugging
libraries (librmi, libattach, libjdwp) and others; `!OpenJDK`'s Info box
lists them. Not in: JVMTI agents other than JDWP, JFR, and GSS-API.

**Fonts.** fontconfig is linked in (`port/src/riscos_fcglue.c`). It uses
PackMan's FontConfig set-up when installed (`UnixFC$Dir`), and adds the
desktop's fonts as the riscos-gtk converter writes them
(`<Choices$Write>.GTK.FontCache`, OpenType). Dialog/SansSerif are Homerton,
Serif Trinity, Monospaced Corpus. `RISCOS_JAVA_FONTS=0` leaves the desktop
fonts out. The fonts are read through fontconfig's cache in
`<Choices$Write>.OpenJDK.FontCache`, made on the first run (about 9 s for 114
files on a Pi 4) and read in about 20 ms after that. A stamp beside it (the
number of fonts, the newest date and the total size) makes it again when the
fonts change, since RISC OS filing systems don't reliably update a
directory's date.

**Sound.** `PLATFORM_API_RISCOS_OSS.c` (patch) plays through UnixLib's
`/dev/dsp`: SharedSoundBuffer when SharedSound, StreamManager and
SharedSoundBuffer are loaded, else DigitalRenderer. MIDI out goes to
`/dev/midi` (MIDISynth, or the MIDI module). No capture, mixer ports or MIDI
in. Java's own software synthesizer (Gervill) also plays through it.

## Layout

- `patches/`: the `riscos` branch as `git format-patch` output against
  `jdk-25.0.5-ga`. Apply with `git am patches/*.patch` on a jdk25u clone.
- `port/include`: compatibility headers forced into every compile
  (`riscos_compat.h`) or standing in for Linux headers UnixLib lacks
  (`mntent.h`, `ucontext.h`, `sys/*`, `linux/*` and others).
- `port/src`: `riscos_compat.c` (small stubs) and `riscos_dl.c`
  (`dlopen`/`dlsym`/`dladdr` over a generated symbol table, since the
  program is static).
- `port/gen-symtab.py`: makes that table from the static libraries.
- `port/ro-*.sh`: configure, make, link and runtime-image scripts;
  `ro-configure-mixed.sh`, `ro-mixed-cc` and `ro-mixed-link.sh` for the
  mixed-linked build (`src/riscos_mixed.c` goes into its program).
- `tests/`: the programs run on the Pi (Npe, Sof, Proc with `kid.c`, Fs,
  Gc, Par, Bench, Hello, Bad, Hi, Exit, MntProbe, Pb, NetT (argument: a step 1-7 or all), Nat (prefs, mgmt, rmi; with RmiHello and RmiHelloImpl), Gfx (draw, image, fonts, fontfile <files>), Snd (list, tone, clip, midi), Mods (argument: a step:
logging, xml, charsets, zipfs, server, http, https, dns, javac; then the test directory), ifconf.c, and `rv/`, which needs
  `RvC` compiled against `v1/RvI.java` and `Rv` against `v2/RvI.java`).

## Building

Needs the RISC OS cross toolchain (crossdev, GCC 10.2,
`arm-riscos-gnueabihf`) with UnixLib 5.0.3.19 (not 5.0.3.15, which breaks Java's fault handling), and a JDK 25 on the
build machine. The scripts work in `$OPENJDK_WORK` (default
`$HOME/openjdk-work`): the JDK in `jdk/` (source in `jdk/src/`, this
repository's `port/` beside it), this repository as `riscos-openjdk/`, JOGL in
`jogamp/` and JNA in `jna-src/`.
The toolchain is in `/opt/rtc/tc`; change `T=` at the scripts' tops.

    git clone https://github.com/openjdk/jdk25u.git src
    cd src && git checkout -b riscos jdk-25.0.5-ga && git am ../patches/*.patch
    # fontconfig for java.desktop, from the riscos-gtk SDK
    # (riscos-gtk-sdk-3.24.41-riscos1.0-rc14.tar.gz, sysroot/riscos-gtk):
    #   lib/libfontconfig.a lib/libexpat.a  -> ../port/lib/fontconfig/
    #   include/fontconfig/                 -> ../port/include/fc/fontconfig/
    ../port/ro-configure.sh
    make CONF=riscos hotspot-server-static-libs java.base-static-libs \
         java.prefs-static-libs java.management-static-libs \
         jdk.management-static-libs java.rmi-static-libs java.desktop-static-libs
    make CONF=riscos static-launcher-only
    ../port/ro-link.sh            # adds the symbol table; must run after every relink
    ../port/ro-image.sh           # lib/modules and friends

On RISC OS, `bin.java` (filetype ELF, `e1f`) sits beside `lib`, `conf`
and `release`. Run it in a TaskWindow, not from a Wimp task's own context.
`JAVA_HOME` is set from the program's path if it isn't already.

### Mixed-linked build

The same JDK can be built mixed-linked (riscos-crossdev `docs/MIXED.md`):
`bin.java` holds UnixLib, libstdc++, libgcc, crossdev's libdl and fontconfig
(1.5 MB stripped), and the JDK's libraries are shared libraries in `lib`
(`libjava/so` and the rest) and `lib.server.libjvm/so`, about 10 MB,
loaded by `ld-riscos/so/2`. The class image (`lib.modules`) is the same as
the static build's. It needs the libdl from riscos-crossdev 1.15-mwc4 or
later with the SONAME-by-leaf match (`RCD=` names the checkout).

    ../port/ro-configure-mixed.sh  # conf riscos-mixed: CC/CXX are port/ro-mixed-cc
    make CONF=riscos-mixed hotspot java.base-libs java.base-launchers \
         java.prefs-libs java.management-libs jdk.management-libs java.desktop-libs
    ../port/ro-mixed-link.sh       # -> romixed/bin/java, romixed/lib/...

On RISC OS (needs SharedUnixLibrary 1.16+, ARMEABISupport 1.08+ (carried in !OpenJDK.Resources), VFPSupport,
and a !SharedLibs with `ld-riscos/so/2` and SOManager; `!OpenJDK.Modules`
loads or checks them all), tell the loader where the libraries are, by the
program's leaf name:

    Set OpenJDK$Path <OpenJDK$Dir>.lib.,<OpenJDK$Dir>.lib.server.
    Set java$LD$Env "LD_LIBRARY_PATH=/OpenJDK:"

`port/riscos/!OpenJDK` has the application's `!Boot`, `!Run`, `!Help` and
`!Sprites`; `port/ro-package.sh` puts the application together (the mixed
build, the image and those) as `dist/!OpenJDK` and `dist/OpenJDK-riscos.zip`.
Run from the application on a Pi 4 in a TaskWindow with a 4000K WimpSlot,
Java passes `-version`, Hello, fonts, sound and javac. RISC OS names are under the allocated
application name **OpenJDK** (`OpenJDK$Dir`, `OpenJDK$Path`, `OpenJDK$MWC`):
"Java" is very probably allocated already. ld-riscos searches both entries
of `OpenJDK$Path` (tested on a Pi 4).

ld-riscos can't give shared libraries thread-local storage, so the mixed
build has none (`RISCOS_NO_TLS`: HotSpot's current thread comes from its
pthread key). Tested on a Pi 4: `-version`, Hello, Bench (53 ms, as static),
39 font families, and Java Sound's mixer, on core 0 and on the worker
cores.

## RISC OS notes

- Page 0 is readable, so loads from null don't fault: every implicit null
  check is an explicit `cmp`/trapping load (`riscos_null_trap`).
- Safepoint polls in C1 code test the polling word instead of faulting.
- `OpenJDK$MWC` (not `UnixLib$MWC`) decides whether Java's threads go to the
  workers. Java turns on UnixLib's worker faults (`UnixLib$MWCFaults`) itself
  while it starts, so faults on a worker resume without setting it (build 57).
- vfork, fork and exec only work on core 0; ProcessBuilder's vfork runs on a
  core-0 helper thread. A vfork child runs to completion before the parent
  goes on.
- A command name without a path is looked up as the OS would for `*name`:
  `Alias$name`, module commands, then Run$Path. PATH isn't used.
- Sockets: a call on a blocking socket waits inside the Internet module, where
  nothing can end it, and the whole program stops. So sockets are always
  non-blocking underneath and blocking operations wait in UnixLib's poll,
  100 ms at a time. The selector is the poll one (no epoll).
- The path separator is `;` (RISC OS paths contain `:`).
- Class names containing `$` can't be file names on RISC OS: no nested
  classes in your own code for now.

## Known gaps

- No IPv6. No MAC addresses: the Internet module's SIOCGIFCONF lists no
  link-level entries (`tests/ifconf.c` shows what it lists).
- Virtual threads doing socket I/O would use the epoll poller, which isn't
  there.
- Desktop: no colour emoji (FreeType in JDK 25 draws them monochrome); no
  JavaFX or LWJGL; JNA needs 5.0 or later (port/jna). OpenGL is 2.1
  (compatibility).
  See `docs/real-app-issues.md`.

## Credits

The RISC OS port is by Andrew Youll. It was written with Anthropic's
Claude as an AI coding assistant; Andrew directs the work and tests on a
Raspberry Pi 4.

## Copyright and licence

The RISC OS port (the patches, `port/` and `tests/`) is Copyright (c) 2026,
Andrew Youll, and is licensed as OpenJDK is: the GNU General Public
License version 2 with the Classpath Exception (`LICENSE`, with
`ASSEMBLY_EXCEPTION` and `ADDITIONAL_LICENSE_INFO` as in OpenJDK). Each of
the port's files carries OpenJDK's standard header. The patches modify
OpenJDK, which is Copyright Oracle and/or its affiliates and other
contributors under the same licence.

Not ours, and under their own licences: `port/include/elf.h` (the GNU C
Library, LGPL 2.1 or later); fontconfig and expat, linked from the
riscos-gtk SDK (MIT-style licences).
