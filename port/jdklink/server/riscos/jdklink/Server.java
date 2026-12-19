/*
 * Copyright (c) 2026, Andrew Youll. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the "Classpath" exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */

package riscos.jdklink;

import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;

/**
 * JDKLink's Java side. A program linked with libjdklink.so (in place of
 * libjvm) talks JNI to this server over a loopback socket, so Java keeps
 * its own task and memory and the program needn't hold a VM.
 *
 * Started by libjdklink as "java ... riscos.jdklink.Server PORT". Each
 * connection gets its own thread, its own class loader (the class path the
 * program gave JNI_CreateJavaVM) and its own table of references.
 *
 * Frames, little-endian: request = u32 length, u8 op, payload;
 * reply = u32 length, u8 flags (bit 0: this operation raised an exception;
 * its payload is then not to be read), payload.
 * Values travel as the JNI type letter says: Z B 1 byte, C S 2, I F 4,
 * J D 8, L [ a u32 handle (0 is null).
 */
public final class Server {
    static final int VERSION = 1;

    // ops (libjdklink's jdklink.c has the same list)
    static final int HELLO = 1, FIND_CLASS = 2, GET_SUPERCLASS = 3, IS_ASSIGNABLE = 4,
        GET_OBJECT_CLASS = 5, IS_INSTANCE_OF = 6, IS_SAME = 7, NEW_REF = 8, DELETE_REF = 9,
        GET_METHOD_ID = 10, GET_FIELD_ID = 11, CALL = 12, GET_FIELD = 13, SET_FIELD = 14,
        NEW_STRING_UTF = 15, NEW_STRING = 16, GET_STRING_UTF = 17, GET_STRING_CHARS = 18,
        ARRAY_LENGTH = 19, NEW_PRIM_ARRAY = 20, GET_ARRAY_REGION = 21, SET_ARRAY_REGION = 22,
        NEW_OBJECT_ARRAY = 23, GET_OBJ_ELEM = 24, SET_OBJ_ELEM = 25, EXC_OCCURRED = 26,
        EXC_CLEAR = 27, EXC_DESCRIBE = 28, THROW = 29, THROW_NEW = 30, ALLOC_OBJECT = 31,
        TO_REFLECTED_METHOD = 34, FROM_REFLECTED_METHOD = 35, FROM_REFLECTED_FIELD = 36,
        TO_REFLECTED_FIELD = 37, GET_REF_TYPE = 38, DEFINE_CLASS = 40, GET_MODULE = 41,
        BYE = 43, ARRAY_INFO = 44;

    // CALL kinds
    static final int K_VIRTUAL = 0, K_NONVIRTUAL = 1, K_STATIC = 2, K_NEW = 3;

    // On RISC OS the task sleeps in Wimp_PollIdle between requests: a client
    // wakes it through a poll word (its address is in OpenJDK$LinkWord), and
    // the requests being served are counted, so the task polls again as soon
    // as they're done. Both natives are in libriscoswimp (the launcher's
    // poller does the rest).
    static boolean wake;
    static int wordAddress;     // (for Link_status: a client can find the word if OpenJDK$LinkWord is lost)
    static native int nativeWord();
    static native void nativeBusy(int delta);
    static void busy(int d) { if (wake) nativeBusy(d); }

    // The programs connected (the launcher asks before a desktop quit while
    // there are any), and the end of a server that quits by itself (it
    // unsets OpenJDK$LinkPort and OpenJDK$LinkWord if they're still its own).
    // Also in libriscoswimp (1.2).
    static boolean desk;
    static native void nativeClients(String names);
    static native void nativeLinkEnd(int port);
    // While every request being served is waiting (sleeping, blocked,
    // Object.wait), the task rests between turns instead of spinning on core 0.
    static native void nativeBlocked(int blocked);
    static boolean blockedHint;

    // ---- the programs connected, the log, and quitting when unused ----
    static final List<Conn> conns = new ArrayList<>();
    static ServerSocket ss;
    static int port;
    static long linger;                 // ms; 0: never quit by itself
    static long lingerFrom;             // when the last program went (0: in use, or never used)
    static PrintStream log;

    // A status file for !OpenJDK's Java details (<Wimp$ScrapDir>.OpenJDK.Link_status):
    // rewritten when something changes (at most every 2 s), deleted on quit.
    static File statusFile;
    static volatile boolean statusDirty = true;
    static final java.util.concurrent.atomic.AtomicLong requestsServed = new java.util.concurrent.atomic.AtomicLong();
    static final java.util.concurrent.atomic.AtomicLong nanosServing = new java.util.concurrent.atomic.AtomicLong();
    static long startedAt;

    static void writeStatus() {
        if (statusFile == null) return;
        StringBuilder b = new StringBuilder();
        long n = requestsServed.get();
        Runtime rt = Runtime.getRuntime();
        synchronized (conns) {
            int named = 0;
            for (Conn c : conns) if (c.named) named++;
            b.append("port=").append(port).append('\n');
            if (wordAddress != 0) b.append("word=").append(wordAddress & 0xFFFFFFFFL).append('\n');
            b.append("started=").append(String.format("%tT", new Date(startedAt))).append('\n');
            b.append("programs=").append(names()).append('\n');
            b.append("connected=").append(named).append('\n');
            b.append("linger=").append(linger / 1000).append('\n');
        }
        b.append("requests=").append(n).append('\n');
        b.append("average_us=").append(n == 0 ? 0 : nanosServing.get() / n / 1000).append('\n');
        b.append("heap_mb=").append((rt.totalMemory() - rt.freeMemory()) >> 20).append('\n');
        b.append("heap_max_mb=").append(rt.maxMemory() >> 20).append('\n');
        try (FileOutputStream o = new FileOutputStream(statusFile)) {
            o.write(b.toString().getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
        } catch (IOException e) {
            // (Java details then says it can't tell)
        }
    }

    static void statusWatch() {
        long last = -1;
        for (;;) {
            try { Thread.sleep(2000); } catch (InterruptedException e) { return; }
            long n = requestsServed.get();
            if (statusDirty || n != last) {
                statusDirty = false;
                last = n;
                writeStatus();
            }
        }
    }

    static synchronized void log(String what) {
        if (log == null) return;
        log.printf("%tT %s%n", new Date(), what);
        log.flush();
    }

    static String names() {             // with conns locked
        LinkedHashMap<String, Integer> n = new LinkedHashMap<>();
        for (Conn c : conns) if (c.named) n.merge(c.name, 1, Integer::sum);
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Integer> e : n.entrySet()) {
            if (b.length() > 0) b.append(", ");
            b.append(e.getKey());
            if (e.getValue() > 1) b.append(" (").append(e.getValue()).append(')');
        }
        return b.toString();
    }

    static void tellDesktop() {         // with conns locked
        if (desk) {
            try { nativeClients(names()); } catch (Throwable e) { desk = false; }
        }
    }

    // A connection counts from when it's accepted (so the server can't quit
    // under a program that is just connecting); it's named and logged at HELLO.
    static boolean accepted(Conn c) {
        synchronized (conns) {
            if (ss.isClosed()) return false;
            conns.add(c);
            lingerFrom = 0;
            return true;
        }
    }

    static void hello(Conn c) {
        synchronized (conns) {
            c.named = true;
            statusDirty = true;
            tellDesktop();
            log("connect " + c.who() + ", " + conns.size() + " connected");
        }
    }

    static void disconnected(Conn c, boolean clean) {
        synchronized (conns) {
            if (!conns.remove(c)) return;
            if (conns.isEmpty()) lingerFrom = System.currentTimeMillis();
            statusDirty = true;
            tellDesktop();
            if (c.named)
                log("disconnect " + c.name + ": " + (clean ? "clean (DestroyJavaVM)" : "lost") + ", "
                    + String.format("%,d", c.requests) + " requests, " + conns.size() + " connected");
        }
    }

    public static void main(String[] a) throws Exception {
        port = Integer.parseInt(a[0]);
        boolean riscos = "RISC OS".equals(System.getProperty("os.name"));
        if (riscos) {
            try {
                System.load(System.getProperty("java.home") + "/lib/libriscoswimp.so");
                wordAddress = nativeWord();
                wake = wordAddress != 0;
            } catch (Throwable e) {
                System.err.println("jdklink: no wake-up word (" + e + "): requests wait for the task's turn");
            }
            try {
                nativeClients("");
                desk = true;
            } catch (Throwable e) {
                // an older libriscoswimp: no question at a desktop quit
            }
        }
        // the log: <Wimp$ScrapDir>.OpenJDK.Link_log (UnixLib's /tmp), new each start
        String lp = System.getProperty("jdklink.log",
            riscos ? "/tmp/OpenJDK/Link_log" : System.getProperty("java.io.tmpdir") + "/jdklink.log");
        try {
            if (!lp.isEmpty()) log = new PrintStream(new FileOutputStream(lp), true, "UTF-8");
        } catch (IOException e) {
            System.err.println("jdklink: no log (" + e + ")");
        }
        String sp = System.getProperty("jdklink.status",
            riscos ? "/tmp/OpenJDK/Link_status" : System.getProperty("java.io.tmpdir") + "/jdklink.status");
        if (!sp.isEmpty()) statusFile = new File(sp);
        startedAt = System.currentTimeMillis();
        // quits by itself this long after the last program goes (OpenJDK$LinkLinger, seconds)
        linger = 120_000;
        String lv = System.getProperty("jdklink.linger", "").trim();
        if (lv.matches("[0-9]+")) linger = Long.parseLong(lv) * 1000;
        log("start: port " + port + ", " + (linger == 0 ? "stays until quit"
            : "quits " + linger / 1000 + " s after the last program goes"));
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            synchronized (conns) {
                log(conns.isEmpty() ? "quit" : "quit, with " + names() + " connected");
            }
            if (desk) {
                try { nativeLinkEnd(port); } catch (Throwable e) { }
            }
            if (statusFile != null) statusFile.delete();
        }));
        ss = new ServerSocket(port, 16, InetAddress.getLoopbackAddress());
        Thread t = new Thread(() -> {
            for (;;) {
                try {
                    Socket s = ss.accept();
                    s.setTcpNoDelay(true);
                    Conn cn = new Conn(s);
                    if (!accepted(cn)) { s.close(); return; }
                    Thread c = new Thread(cn::run, "jdklink-" + s.getPort());
                    c.setDaemon(true);
                    c.start();
                } catch (IOException e) {
                    if (!ss.isClosed()) System.err.println("jdklink: accept: " + e);
                    return;
                }
            }
        }, "jdklink-accept");
        t.start();
        writeStatus();
        Thread st = new Thread(Server::statusWatch, "jdklink-status");
        st.setDaemon(true);
        st.start();
        if (desk) {
            try {
                nativeBlocked(0);
                Thread m = new Thread(Server::blockedWatch, "jdklink-blocked");
                m.setDaemon(true);
                m.start();
            } catch (Throwable e) {
                // an older libriscoswimp
            }
        }
        if (linger > 0) {
            // A server that was started but never used also goes, in time.
            synchronized (conns) { lingerFrom = System.currentTimeMillis(); }
            Thread w = new Thread(Server::watch, "jdklink-linger");
            w.setDaemon(true);
            w.start();
        }
        // main returns; the launcher keeps the task polling (-Driscos.task=early)
    }

    static void blockedWatch() {
        for (;;) {
            try { Thread.sleep(20); } catch (InterruptedException e) { return; }
            boolean serving = false, running = false;
            synchronized (conns) {
                for (Conn c : conns) {
                    if (!c.serving) continue;
                    serving = true;
                    Thread.State st = c.thread != null ? c.thread.getState() : Thread.State.RUNNABLE;
                    if (st != Thread.State.WAITING && st != Thread.State.TIMED_WAITING && st != Thread.State.BLOCKED)
                        running = true;
                }
            }
            boolean b = serving && !running;
            if (b != blockedHint) {
                blockedHint = b;
                nativeBlocked(b ? 1 : 0);
            }
        }
    }

    static void watch() {
        for (;;) {
            try { Thread.sleep(5000); } catch (InterruptedException e) { return; }
            synchronized (conns) {
                // A connection that never said HELLO in 30 s (a program that
                // froze while connecting) doesn't keep the server.
                long now = System.currentTimeMillis();
                boolean active = false;
                for (Conn c : conns) if (c.named || now - c.acceptedAt < 30_000) active = true;
                if (active) continue;
                if (lingerFrom == 0) lingerFrom = now;
                if (now - lingerFrom < linger) continue;
                // no program for a while: stop taking connections, then go
                try { ss.close(); } catch (IOException e) { }
                if (desk) {
                    try { nativeLinkEnd(port); } catch (Throwable e) { }
                }
                log("no programs for " + linger / 1000 + " s");
            }
            System.exit(0);
        }
    }

    // ---- one connected program ----
    static final class Conn {
        final Socket sock;
        DataInputStream in;
        OutputStream out;
        ClassLoader loader = ClassLoader.getSystemClassLoader();
        final Map<Integer, Object> refs = new HashMap<>();
        final Map<Integer, Integer> kinds = new HashMap<>();     // 1 local, 2 global, 3 weak
        final List<Member> members = new ArrayList<>();          // method and field ids (index + 1)
        final List<String> sigs = new ArrayList<>();
        final Map<String, Integer> memberIds = new HashMap<>();  // the same member keeps its id
        int next = 1;
        String name = "a program";      // (1.2: HELLO says)
        int handle;
        boolean named;                  // HELLO has been served
        final long acceptedAt = System.currentTimeMillis();
        volatile boolean serving;       // a request is being served
        Thread thread;
        long requests;
        Throwable pending;
        boolean raised;          // this operation left an exception pending
        ByteBuffer rb = ByteBuffer.allocate(256).order(ByteOrder.LITTLE_ENDIAN);

        Conn(Socket s) { sock = s; }

        String who() { return handle != 0 ? name + String.format(" (&%08X)", handle) : name; }

        void run() {
            boolean clean = false, said = false;
            thread = Thread.currentThread();
            try {
                in = new DataInputStream(new BufferedInputStream(sock.getInputStream(), 65536));
                out = new BufferedOutputStream(sock.getOutputStream(), 65536);
                byte[] buf = new byte[256];
                for (;;) {
                    int len = Integer.reverseBytes(in.readInt());
                    busy(1);
                    serving = true;
                    try {
                    if (len > buf.length) buf = new byte[Math.max(len, buf.length * 2)];
                    in.readFully(buf, 0, len);
                    ByteBuffer q = ByteBuffer.wrap(buf, 0, len).order(ByteOrder.LITTLE_ENDIAN);
                    int op = q.get() & 0xFF;
                    rb.clear();
                    raised = false;
                    requests++;
                    if (op == BYE) {
                        // (libjdklink 1.3 doesn't wait for this reply, and may be gone)
                        clean = true;
                        try { reply(); } catch (IOException e) { }
                        break;
                    }
                    long t0 = System.nanoTime();
                    try {
                        handle(op, q);
                        if (op == HELLO && !said) { said = true; hello(this); }
                    } catch (Throwable e) {
                        // a failure of the operation itself becomes the pending exception
                        pending = e;
                        raised = true;
                        rb.clear();
                    }
                    nanosServing.addAndGet(System.nanoTime() - t0);
                    requestsServed.incrementAndGet();
                    reply();
                    } finally {
                        serving = false;
                        busy(-1);
                    }
                }
            } catch (EOFException e) {
                // the program went away
            } catch (IOException e) {
                System.err.println("jdklink: " + e);
            } finally {
                refs.clear();
                try { sock.close(); } catch (IOException e) { }
                disconnected(this, clean);
            }
        }

        void reply() throws IOException {
            int n = rb.position();
            byte[] h = { (byte)(n + 1), (byte)((n + 1) >> 8), (byte)((n + 1) >> 16), (byte)((n + 1) >> 24),
                         (byte)(raised ? 1 : 0) };
            out.write(h);
            out.write(rb.array(), 0, n);
            out.flush();
        }

        void need(int n) {
            if (rb.remaining() < n) {
                ByteBuffer b = ByteBuffer.allocate(Math.max(rb.capacity() * 2, rb.position() + n + 64))
                    .order(ByteOrder.LITTLE_ENDIAN);
                rb.flip();
                b.put(rb);
                rb = b;
            }
        }
        void putI(int v) { need(4); rb.putInt(v); }
        void putB(int v) { need(1); rb.put((byte)v); }
        void putBytes(byte[] b) { putI(b.length); need(b.length); rb.put(b); }

        // ---- references ----
        int ref(Object o, int kind) {
            if (o == null) return 0;
            int id = next++;
            if (next == 0) next = 1;
            refs.put(id, o);
            kinds.put(id, kind);
            return id;
        }
        int ref(Object o) { return ref(o, 1); }
        Object obj(int id) {
            if (id == 0) return null;
            Object o = refs.get(id);
            if (o == null) throw new IllegalStateException("jdklink: stale reference " + id);
            return o;
        }
        Class<?> cls(int id) { return (Class<?>)obj(id); }
        static String str(ByteBuffer q) {
            int n = q.getInt();
            byte[] b = new byte[n];
            q.get(b);
            return new String(b, java.nio.charset.StandardCharsets.UTF_8);
        }

        // ---- classes and descriptors ----
        Class<?> findClass(String name) throws ClassNotFoundException {
            String n = name.replace('/', '.');
            return Class.forName(n, false, loader);
        }
        Class<?> typeOf(String d, int[] pos) throws ClassNotFoundException {
            char c = d.charAt(pos[0]++);
            switch (c) {
                case 'Z': return boolean.class; case 'B': return byte.class;
                case 'C': return char.class;    case 'S': return short.class;
                case 'I': return int.class;     case 'J': return long.class;
                case 'F': return float.class;   case 'D': return double.class;
                case 'V': return void.class;
                case 'L': {
                    int e = d.indexOf(';', pos[0]);
                    String n = d.substring(pos[0], e);
                    pos[0] = e + 1;
                    return findClass(n);
                }
                case '[': {
                    int s = pos[0] - 1;
                    typeOf(d, pos);
                    return Class.forName(d.substring(s, pos[0]).replace('/', '.'), false, loader);
                }
            }
            throw new IllegalArgumentException("jdklink: bad descriptor " + d);
        }
        static String desc(Class<?> c) {
            if (c.isPrimitive()) {
                if (c == boolean.class) return "Z"; if (c == byte.class) return "B";
                if (c == char.class) return "C";    if (c == short.class) return "S";
                if (c == int.class) return "I";     if (c == long.class) return "J";
                if (c == float.class) return "F";   if (c == double.class) return "D";
                return "V";
            }
            if (c.isArray()) return c.getName().replace('.', '/');
            return "L" + c.getName().replace('.', '/') + ";";
        }
        static String desc(Executable e) {
            StringBuilder s = new StringBuilder("(");
            for (Class<?> p : e.getParameterTypes()) s.append(desc(p));
            s.append(')').append(e instanceof Method ? desc(((Method)e).getReturnType()) : "V");
            return s.toString();
        }

        Executable findMethod(Class<?> c, String name, String sig, boolean isStatic) throws Exception {
            int[] pos = { 1 };
            List<Class<?>> ps = new ArrayList<>();
            while (sig.charAt(pos[0]) != ')') ps.add(typeOf(sig, pos));
            Class<?>[] pa = ps.toArray(new Class<?>[0]);
            if (name.equals("<init>")) {
                Constructor<?> k = c.getDeclaredConstructor(pa);
                access(k);
                return k;
            }
            // the class, its superclasses, then the interfaces (default methods)
            Deque<Class<?>> todo = new ArrayDeque<>();
            Set<Class<?>> seen = new HashSet<>();
            todo.add(c);
            while (!todo.isEmpty()) {
                Class<?> k = todo.poll();
                if (!seen.add(k)) continue;
                for (Method m : k.getDeclaredMethods()) {
                    if (m.getName().equals(name) && Modifier.isStatic(m.getModifiers()) == isStatic
                            && desc(m).equals(sig)) {
                        access(m);
                        return m;
                    }
                }
                if (k.getSuperclass() != null) todo.add(k.getSuperclass());
                todo.addAll(Arrays.asList(k.getInterfaces()));
            }
            if (c.isInterface() && !isStatic) {
                for (Method m : Object.class.getDeclaredMethods())
                    if (m.getName().equals(name) && desc(m).equals(sig)) return m;
            }
            throw new NoSuchMethodError(name + sig);
        }
        Field findField(Class<?> c, String name, String sig, boolean isStatic) throws Exception {
            Deque<Class<?>> todo = new ArrayDeque<>();
            Set<Class<?>> seen = new HashSet<>();
            todo.add(c);
            while (!todo.isEmpty()) {
                Class<?> k = todo.poll();
                if (!seen.add(k)) continue;
                for (Field f : k.getDeclaredFields()) {
                    if (f.getName().equals(name) && Modifier.isStatic(f.getModifiers()) == isStatic
                            && desc(f.getType()).equals(sig)) {
                        access(f);
                        return f;
                    }
                }
                if (k.getSuperclass() != null) todo.add(k.getSuperclass());
                todo.addAll(Arrays.asList(k.getInterfaces()));
            }
            throw new NoSuchFieldError(name);
        }
        static void access(AccessibleObject o) {
            try { o.setAccessible(true); } catch (RuntimeException e) { /* public access only */ }
        }
        int member(Member m, String sig) {
            String key = m.getDeclaringClass().getName() + "." + m.getName() + sig
                + (m instanceof Field ? "F" : "M") + System.identityHashCode(m.getDeclaringClass());
            Integer id = memberIds.get(key);
            if (id != null) return id;
            members.add(m);
            sigs.add(sig);
            memberIds.put(key, members.size());
            return members.size();
        }

        // ---- values ----
        Object getVal(ByteBuffer q, char t) {
            switch (t) {
                case 'Z': return q.get() != 0;
                case 'B': return q.get();
                case 'C': return q.getChar();
                case 'S': return q.getShort();
                case 'I': return q.getInt();
                case 'J': return q.getLong();
                case 'F': return q.getFloat();
                case 'D': return q.getDouble();
                default:  return obj(q.getInt());
            }
        }
        void putVal(Object v, char t) {
            need(8);
            switch (t) {
                case 'V': break;
                case 'Z': rb.put((byte)(v != null && (Boolean)v ? 1 : 0)); break;
                case 'B': rb.put(v == null ? 0 : (Byte)v); break;
                case 'C': rb.putChar(v == null ? 0 : (Character)v); break;
                case 'S': rb.putShort(v == null ? 0 : (Short)v); break;
                case 'I': rb.putInt(v == null ? 0 : (Integer)v); break;
                case 'J': rb.putLong(v == null ? 0 : (Long)v); break;
                case 'F': rb.putFloat(v == null ? 0 : (Float)v); break;
                case 'D': rb.putDouble(v == null ? 0 : (Double)v); break;
                default:  rb.putInt(ref(v));
            }
        }
        static char retType(String sig) {
            return sig.charAt(sig.indexOf(')') + 1);
        }
        static List<Character> argTypes(String sig) {
            List<Character> l = new ArrayList<>();
            int i = 1;
            while (sig.charAt(i) != ')') {
                char c = sig.charAt(i);
                l.add(c == '[' ? '[' : c);
                while (sig.charAt(i) == '[') i++;
                if (sig.charAt(i) == 'L') i = sig.indexOf(';', i);
                i++;
            }
            return l;
        }

        // ---- strings in JNI's modified UTF-8 ----
        static byte[] mutf8(String s) {
            ByteArrayOutputStream b = new ByteArrayOutputStream(s.length() + 8);
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c != 0 && c < 0x80) b.write(c);
                else if (c < 0x800) { b.write(0xC0 | (c >> 6)); b.write(0x80 | (c & 0x3F)); }
                else { b.write(0xE0 | (c >> 12)); b.write(0x80 | ((c >> 6) & 0x3F)); b.write(0x80 | (c & 0x3F)); }
            }
            return b.toByteArray();
        }
        static String unmutf8(byte[] b) {
            StringBuilder s = new StringBuilder(b.length);
            for (int i = 0; i < b.length; ) {
                int c = b[i++] & 0xFF;
                if (c < 0x80) s.append((char)c);
                else if ((c & 0xE0) == 0xC0 && i < b.length) s.append((char)(((c & 0x1F) << 6) | (b[i++] & 0x3F)));
                else if ((c & 0xF0) == 0xE0 && i + 1 < b.length) {
                    s.append((char)(((c & 0x0F) << 12) | ((b[i] & 0x3F) << 6) | (b[i + 1] & 0x3F)));
                    i += 2;
                } else if ((c & 0xF8) == 0xF0 && i + 2 < b.length) {
                    // plain UTF-8 4-byte form, which C callers often give
                    int cp = ((c & 0x07) << 18) | ((b[i] & 0x3F) << 12) | ((b[i + 1] & 0x3F) << 6) | (b[i + 2] & 0x3F);
                    s.appendCodePoint(cp);
                    i += 3;
                } else s.append('\uFFFD');
            }
            return s.toString();
        }

        // ---- the operations ----
        void handle(int op, ByteBuffer q) throws Throwable {
            switch (op) {
            case HELLO: {
                int n = q.getInt();
                List<URL> urls = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    String p = str(q);
                    if (!p.isEmpty()) urls.add(new File(p).toURI().toURL());
                }
                if (!urls.isEmpty())
                    loader = new URLClassLoader(urls.toArray(new URL[0]), ClassLoader.getSystemClassLoader());
                Thread.currentThread().setContextClassLoader(loader);
                if (q.hasRemaining()) {             // libjdklink 1.2: the program's name and task handle
                    String nm = str(q).trim();
                    if (!nm.isEmpty()) name = nm;
                    if (q.remaining() >= 4) handle = q.getInt();
                }
                putI(VERSION);
                putI(0x00150000);       // JNI_VERSION_21 (JDK 25)
                break;
            }
            case FIND_CLASS: {
                String n = str(q);
                try {
                    putI(ref(findClass(n)));
                } catch (ClassNotFoundException e) {
                    NoClassDefFoundError x = new NoClassDefFoundError(n);
                    x.initCause(e);
                    throw x;
                }
                break;
            }
            case GET_SUPERCLASS:
                putI(ref(cls(q.getInt()).getSuperclass()));
                break;
            case IS_ASSIGNABLE: {
                Class<?> a = cls(q.getInt()), b = cls(q.getInt());
                putB(b.isAssignableFrom(a) ? 1 : 0);
                break;
            }
            case GET_OBJECT_CLASS:
                putI(ref(obj(q.getInt()).getClass()));
                break;
            case IS_INSTANCE_OF: {
                Object o = obj(q.getInt());
                Class<?> c = cls(q.getInt());
                putB(o == null || c.isInstance(o) ? 1 : 0);
                break;
            }
            case IS_SAME: {
                int a = q.getInt(), b = q.getInt();
                Object x = a == 0 ? null : refs.get(a), y = b == 0 ? null : refs.get(b);
                putB(x == y ? 1 : 0);
                break;
            }
            case NEW_REF: {
                int id = q.getInt(), kind = q.get();
                putI(ref(id == 0 ? null : refs.get(id), kind));
                break;
            }
            case DELETE_REF: {
                int id = q.getInt();
                refs.remove(id);
                kinds.remove(id);
                break;
            }
            case GET_REF_TYPE: {
                Integer k = kinds.get(q.getInt());
                putI(k == null ? 0 : k);
                break;
            }
            case GET_METHOD_ID: {
                Class<?> c = cls(q.getInt());
                String name = str(q), sig = str(q);
                boolean st = q.get() != 0;
                Executable e = findMethod(c, name, sig, st);
                putI(member(e, sig));
                break;
            }
            case GET_FIELD_ID: {
                Class<?> c = cls(q.getInt());
                String name = str(q), sig = str(q);
                boolean st = q.get() != 0;
                putI(member(findField(c, name, sig, st), sig));
                break;
            }
            case CALL: {
                int kind = q.get();
                Object target = obj(q.getInt());
                int mid = q.getInt();
                Member m = members.get(mid - 1);
                String sig = sigs.get(mid - 1);
                List<Character> ts = argTypes(sig);
                Object[] args = new Object[ts.size()];
                for (int i = 0; i < args.length; i++) args[i] = getVal(q, ts.get(i));
                char rt = kind == K_NEW ? 'L' : retType(sig);
                Object r = null;
                try {
                    if (m instanceof Constructor) {
                        Constructor<?> k = (Constructor<?>)m;
                        if (kind == K_NEW) r = k.newInstance(args);
                        else throw new IllegalArgumentException("jdklink: a constructor called as a method");
                    } else {
                        Method me = (Method)m;
                        // K_NONVIRTUAL is called virtually: reflection can't do otherwise
                        r = me.invoke(kind == K_STATIC ? null : target, args);
                    }
                } catch (InvocationTargetException e) {
                    pending = e.getCause();
                    raised = true;
                    rb.clear();
                    putVal(null, rt);
                    break;
                }
                putVal(r, rt);
                break;
            }
            case GET_FIELD: {
                boolean st = q.get() != 0;
                Object target = obj(q.getInt());
                Field f = (Field)members.get(q.getInt() - 1);
                putVal(f.get(st ? null : target), desc(f.getType()).charAt(0));
                break;
            }
            case SET_FIELD: {
                boolean st = q.get() != 0;
                Object target = obj(q.getInt());
                Field f = (Field)members.get(q.getInt() - 1);
                f.set(st ? null : target, getVal(q, desc(f.getType()).charAt(0)));
                break;
            }
            case NEW_STRING_UTF: {
                int n = q.getInt();
                byte[] b = new byte[n];
                q.get(b);
                putI(ref(unmutf8(b)));
                break;
            }
            case NEW_STRING: {
                int n = q.getInt();
                char[] c = new char[n];
                for (int i = 0; i < n; i++) c[i] = q.getChar();
                putI(ref(new String(c)));
                break;
            }
            case GET_STRING_UTF:
                putBytes(mutf8((String)obj(q.getInt())));
                break;
            case GET_STRING_CHARS: {
                String s = (String)obj(q.getInt());
                putI(s.length());
                need(s.length() * 2);
                for (int i = 0; i < s.length(); i++) rb.putChar(s.charAt(i));
                break;
            }
            case ARRAY_LENGTH:
                putI(Array.getLength(obj(q.getInt())));
                break;
            case NEW_PRIM_ARRAY: {
                char t = (char)q.get();
                int n = q.getInt();
                putI(ref(Array.newInstance(prim(t), n)));
                break;
            }
            case GET_ARRAY_REGION: {
                Object a = obj(q.getInt());
                char t = (char)q.get();
                int s = q.getInt(), n = q.getInt();
                if (s < 0 || n < 0 || s + n > Array.getLength(a))
                    throw new ArrayIndexOutOfBoundsException(s + "+" + n);
                need(n * 8);
                for (int i = 0; i < n; i++) putPrim(Array.get(a, s + i), t);
                break;
            }
            case SET_ARRAY_REGION: {
                Object a = obj(q.getInt());
                char t = (char)q.get();
                int s = q.getInt(), n = q.getInt();
                if (s < 0 || n < 0 || s + n > Array.getLength(a))
                    throw new ArrayIndexOutOfBoundsException(s + "+" + n);
                for (int i = 0; i < n; i++) Array.set(a, s + i, getVal(q, t));
                break;
            }
            case NEW_OBJECT_ARRAY: {
                int n = q.getInt();
                Class<?> c = cls(q.getInt());
                Object init = obj(q.getInt());
                Object[] a = (Object[])Array.newInstance(c, n);
                if (init != null) Arrays.fill(a, init);
                putI(ref(a));
                break;
            }
            case GET_OBJ_ELEM: {
                Object[] a = (Object[])obj(q.getInt());
                putI(ref(a[q.getInt()]));
                break;
            }
            case SET_OBJ_ELEM: {
                Object[] a = (Object[])obj(q.getInt());
                int i = q.getInt();
                a[i] = obj(q.getInt());
                break;
            }
            case EXC_OCCURRED: {
                Throwable t = pending;
                putI(ref(t));
                break;
            }
            case EXC_CLEAR:
                pending = null;
                break;
            case EXC_DESCRIBE: {
                Throwable t = pending;
                pending = null;
                StringWriter w = new StringWriter();
                if (t != null) t.printStackTrace(new PrintWriter(w));
                putBytes(w.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                break;
            }
            case THROW:
                pending = (Throwable)obj(q.getInt());
                raised = true;
                break;
            case THROW_NEW: {
                Class<?> c = cls(q.getInt());
                String msg = str(q);
                Throwable t;
                try {
                    t = (Throwable)c.getConstructor(String.class).newInstance(msg);
                } catch (NoSuchMethodException e) {
                    t = (Throwable)c.getConstructor().newInstance();
                }
                pending = t;
                raised = true;
                break;
            }
            case ALLOC_OBJECT:
                throw new UnsupportedOperationException("jdklink: AllocObject isn't supported");
            case TO_REFLECTED_METHOD: {
                q.getInt();                         // the class
                putI(ref(members.get(q.getInt() - 1)));
                break;
            }
            case TO_REFLECTED_FIELD: {
                q.getInt();
                putI(ref(members.get(q.getInt() - 1)));
                break;
            }
            case FROM_REFLECTED_METHOD: {
                Executable e = (Executable)obj(q.getInt());
                access(e);
                String sig = desc(e);
                putI(member(e, sig));
                putB(Modifier.isStatic(e.getModifiers()) ? 1 : 0);
                putBytes(sig.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                break;
            }
            case FROM_REFLECTED_FIELD: {
                Field f = (Field)obj(q.getInt());
                access(f);
                String sig = desc(f.getType());
                putI(member(f, sig));
                putB(Modifier.isStatic(f.getModifiers()) ? 1 : 0);
                putBytes(sig.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                break;
            }
            case DEFINE_CLASS: {
                String name = str(q);
                q.getInt();                         // the loader: ours is used
                int n = q.getInt();
                byte[] b = new byte[n];
                q.get(b);
                Method d = ClassLoader.class.getDeclaredMethod("defineClass", String.class, byte[].class, int.class, int.class);
                d.setAccessible(true);
                putI(ref(d.invoke(loader, name.isEmpty() ? null : name.replace('/', '.'), b, 0, n)));
                break;
            }
            case ARRAY_INFO: {
                Object a = obj(q.getInt());
                Class<?> c = a.getClass().getComponentType();
                if (c == null) throw new IllegalArgumentException("jdklink: not an array");
                putB(c.isPrimitive() ? desc(c).charAt(0) : 'L');
                putI(Array.getLength(a));
                break;
            }
            case GET_MODULE:
                putI(ref(cls(q.getInt()).getModule()));
                break;
            default:
                throw new UnsupportedOperationException("jdklink: op " + op);
            }
        }

        static Class<?> prim(char t) {
            switch (t) {
                case 'Z': return boolean.class; case 'B': return byte.class;
                case 'C': return char.class;    case 'S': return short.class;
                case 'I': return int.class;     case 'J': return long.class;
                case 'F': return float.class;   default:  return double.class;
            }
        }
        void putPrim(Object v, char t) {
            switch (t) {
                case 'Z': rb.put((byte)((Boolean)v ? 1 : 0)); break;
                case 'B': rb.put((Byte)v); break;
                case 'C': rb.putChar((Character)v); break;
                case 'S': rb.putShort((Short)v); break;
                case 'I': rb.putInt((Integer)v); break;
                case 'J': rb.putLong((Long)v); break;
                case 'F': rb.putFloat((Float)v); break;
                default:  rb.putDouble((Double)v); break;
            }
        }
    }
}
