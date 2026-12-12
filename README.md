# OpenJDK 25 for RISC OS

A port of OpenJDK (jdk25u, tag `jdk-25.0.5-ga`) to RISC OS on ARM: HotSpot
ARM32 with the C1 JIT and Serial GC, 25 modules (below), headless, linked as one
static ELF against UnixLib. On a Raspberry Pi 4 with Multicore's MWC module,
Java threads can run on the worker cores.

Status (11 Dec 2026, UnixLib 5.0.3.14-rc1, MWC 0.46c, Pi 4):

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
`static-launcher-only`). Not in yet: java.desktop (AWT), jdk.net (Linux
socket options), and the attach/diagnostic services, JVMTI and JFR.
java.desktop is headless for now: Java2D, ImageIO, fonts and sound, no
windows yet (the Wimp toolkit is next).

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
`arm-riscos-gnueabihf`) with UnixLib rc69 or later, and a JDK 25 on the
build machine. The scripts use `$OPENJDK_WORK/jdk` (source in `src/`, this
`port/` beside it) and `/opt/rtc/tc`; change `J=` and `T=` at their tops.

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

On RISC OS (needs SharedUnixLibrary 1.16+, ARMEABISupport, and a !SharedLibs
with `ld-riscos/so/2`), tell the loader where the libraries are, by the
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
  workers; `UnixLib$MWCFaults 1` is needed for faults on a worker to resume.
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
  there. No AWT windows yet (a Wimp toolkit is planned).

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
