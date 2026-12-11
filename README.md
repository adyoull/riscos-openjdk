# OpenJDK 25 for RISC OS

A port of OpenJDK (jdk25u, tag `jdk-25.0.5-ga`) to RISC OS on ARM: HotSpot
ARM32 with the C1 JIT and Serial GC, 18 modules (below), headless, linked as one
static ELF against UnixLib. On a Raspberry Pi 4 with Multicore's MWC module,
Java threads can run on the worker cores.

Status (11 Dec 2026, UnixLib rc69, MWC 0.46, Pi 4):

| | core 0 | worker cores (`Java$MWC 1`) |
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
| HTTPS (TLS 1.3, HTTP/2) with java.net.http and HttpsURLConnection | ok | not yet run |
| java.logging, java.xml (DOM, XPath, transform), java.sql, jdk.charsets | ok | not yet run |
| jdk.zipfs, jdk.httpserver, JNDI DNS (jdk.naming.dns) | ok | not yet run |
| javac on the Pi (`javax.tools`, about 3 s for a small class) | ok | not yet run |

Modules in the image: java.base, java.logging, java.xml, java.net.http,
java.naming, java.sql, java.transaction.xa, java.scripting, java.compiler,
jdk.compiler, jdk.internal.opt, jdk.zipfs, jdk.charsets, jdk.unsupported,
jdk.httpserver, jdk.jartool, java.security.sasl, jdk.naming.dns (58 MB
`lib/modules`). Modules with native libraries of their own (java.desktop,
java.prefs, java.management, ...) aren't in yet.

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
- `port/ro-*.sh`: configure, make, link and runtime-image scripts.
- `tests/`: the programs run on the Pi (Npe, Sof, Proc with `kid.c`, Fs,
  Gc, Par, Bench, Hello, Bad, Hi, Exit, MntProbe, Pb, NetT (argument: a step 1-7 or all), Mods (argument: a step:
logging, xml, charsets, zipfs, server, http, https, dns, javac; then the test directory), ifconf.c, and `rv/`, which needs
  `RvC` compiled against `v1/RvI.java` and `Rv` against `v2/RvI.java`).

## Building

Needs the RISC OS cross toolchain (crossdev, GCC 10.2,
`arm-riscos-gnueabihf`) with UnixLib rc69 or later, and a JDK 25 on the
build machine. The scripts use `$OPENJDK_WORK/jdk` (source in `src/`, this
`port/` beside it) and `/opt/rtc/tc`; change `J=` and `T=` at their tops.

    git clone https://github.com/openjdk/jdk25u.git src
    cd src && git checkout -b riscos jdk-25.0.5-ga && git am ../patches/*.patch
    ../port/ro-configure.sh
    make CONF=riscos hotspot-server-static-libs java.base-static-libs
    make CONF=riscos static-launcher-only
    ../port/ro-link.sh            # adds the symbol table; must run after every relink
    ../port/ro-image.sh           # lib/modules and friends

On RISC OS, `bin.java` (filetype ELF, `e1f`) sits beside `lib`, `conf`
and `release`. Run it in a TaskWindow, not from a Wimp task's own context.
`JAVA_HOME` is set from the program's path if it isn't already.

## RISC OS notes

- Page 0 is readable, so loads from null don't fault: every implicit null
  check is an explicit `cmp`/trapping load (`riscos_null_trap`).
- Safepoint polls in C1 code test the polling word instead of faulting.
- `Java$MWC` (not `UnixLib$MWC`) decides whether Java's threads go to the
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
  there. Only `java.base` is built. No AWT yet (a Wimp toolkit is planned).

## Licence

The patches modify OpenJDK and are under its licence, GPL v2 with the
Classpath Exception. `port/include/elf.h` is from the GNU C Library (LGPL).
