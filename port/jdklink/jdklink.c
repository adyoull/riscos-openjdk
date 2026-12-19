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
 */

/*
 * libjdklink: JNI for a program that doesn't hold a Java VM.
 *
 * A program (GNU Octave, for one) links this library where it would load
 * libjvm. JNI_CreateJavaVM connects to JDKLink's server, riscos.jdklink.Server
 * in !OpenJDK, over a loopback socket, starting it as a task of its own if
 * it isn't running. Every JNI function then becomes one request to the
 * server, so Java keeps its own task and memory, and the program needs no
 * Java unless it uses it. Without !OpenJDK, JNI_CreateJavaVM returns an
 * error (jdklink_error() says why) and the program carries on without Java.
 *
 * References are the server's handles (a jobject is a handle, never an
 * address). Method and field IDs point at small records here that keep the
 * signature, so arguments and results can be sent in the server's format.
 *
 * Not possible across the socket: native methods implemented in the program
 * (RegisterNatives records them, but Java calling one gets
 * UnsatisfiedLinkError), direct buffers, monitors (MonitorEnter/Exit
 * succeed and do nothing) and AllocObject. Nonvirtual calls are made
 * virtually.
 *
 * Built for RISC OS; with -DJDKLINK_HOST it builds on Linux for testing
 * against a server started by hand (JDKLINK_PORT).
 *
 * The protocol is in Server.java: little-endian frames, request = u32
 * length, u8 op, payload; reply = u32 length, u8 flags (bit 0: the operation
 * raised an exception), payload.
 */

#define _GNU_SOURCE 1
#include <errno.h>
#include <pthread.h>
#include <stdarg.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <unistd.h>
#include <sys/socket.h>
#include <sys/ioctl.h>
#include <sys/select.h>
#include <sys/stat.h>
#include <netinet/in.h>
#include <netinet/tcp.h>
#include <arpa/inet.h>

#include <jni.h>

#ifndef JDKLINK_HOST
#include <kernel.h>
#include <swis.h>
#include <unixlib/local.h>
#endif

#define JDKLINK_VERSION "1.5"
#define PROTOCOL 1

#define EXPORT __attribute__((visibility("default")))

/* ops: the same list as Server.java's */
enum {
    HELLO = 1, FIND_CLASS = 2, GET_SUPERCLASS = 3, IS_ASSIGNABLE = 4, GET_OBJECT_CLASS = 5,
    IS_INSTANCE_OF = 6, IS_SAME = 7, NEW_REF = 8, DELETE_REF = 9, GET_METHOD_ID = 10,
    GET_FIELD_ID = 11, CALL = 12, GET_FIELD = 13, SET_FIELD = 14, NEW_STRING_UTF = 15,
    NEW_STRING = 16, GET_STRING_UTF = 17, GET_STRING_CHARS = 18, ARRAY_LENGTH = 19,
    NEW_PRIM_ARRAY = 20, GET_ARRAY_REGION = 21, SET_ARRAY_REGION = 22, NEW_OBJECT_ARRAY = 23,
    GET_OBJ_ELEM = 24, SET_OBJ_ELEM = 25, EXC_OCCURRED = 26, EXC_CLEAR = 27, EXC_DESCRIBE = 28,
    THROW = 29, THROW_NEW = 30, ALLOC_OBJECT = 31, TO_REFLECTED_METHOD = 34,
    FROM_REFLECTED_METHOD = 35, FROM_REFLECTED_FIELD = 36, TO_REFLECTED_FIELD = 37,
    GET_REF_TYPE = 38, DEFINE_CLASS = 40, GET_MODULE = 41, BYE = 43, ARRAY_INFO = 44
};
enum { K_VIRTUAL = 0, K_NONVIRTUAL = 1, K_STATIC = 2, K_NEW = 3 };

/* ---- the connection ---- */

static struct {
    int fd;                     /* -1: none */
    pthread_mutex_t mu;
    int exc;                    /* an exception is pending */
    jint jni_version;           /* the server's */
    unsigned char *out;         /* request being built */
    size_t on, ocap;
    unsigned char *in;          /* reply payload */
    size_t in_len, ip, icap;
    int broken;                 /* the server went away */
} L = { -1, PTHREAD_MUTEX_INITIALIZER, 0, JNI_VERSION_1_8, 0, 0, 0, 0, 0, 0, 0, 0 };

static char last_error[512];

static void set_error(const char *fmt, ...)
{
    va_list a;
    va_start(a, fmt);
    vsnprintf(last_error, sizeof last_error, fmt, a);
    va_end(a);
}

/** Why JNI_CreateJavaVM failed, or "" if it didn't. */
EXPORT const char *jdklink_error(void)
{
    return last_error;
}

/** libjdklink's version, for a program's "version" output. */
EXPORT const char *jdklink_version(void)
{
    return JDKLINK_VERSION;
}

static void oneed(size_t n)
{
    if (L.on + n > L.ocap) {
        size_t c = L.ocap ? L.ocap * 2 : 1024;
        while (c < L.on + n) c *= 2;
        L.out = realloc(L.out, c);
        if (L.out == NULL) { fprintf(stderr, "jdklink: out of memory\n"); abort(); }
        L.ocap = c;
    }
}
static void put_u8(unsigned v) { oneed(1); L.out[L.on++] = (unsigned char) v; }
static void put_u16(unsigned v) { oneed(2); L.out[L.on++] = v; L.out[L.on++] = v >> 8; }
static void put_u32(uint32_t v)
{
    oneed(4);
    L.out[L.on++] = v; L.out[L.on++] = v >> 8; L.out[L.on++] = v >> 16; L.out[L.on++] = v >> 24;
}
static void put_u64(uint64_t v) { put_u32((uint32_t) v); put_u32((uint32_t) (v >> 32)); }
static void put_bytes(const void *p, size_t n)
{
    put_u32((uint32_t) n);
    oneed(n);
    if (n) memcpy(L.out + L.on, p, n);
    L.on += n;
}
static void put_str(const char *s) { put_bytes(s ? s : "", s ? strlen(s) : 0); }
static void put_ref(const void *o) { put_u32((uint32_t) (uintptr_t) o); }

static unsigned get_u8(void) { return L.ip < L.in_len ? L.in[L.ip++] : 0; }
static unsigned get_u16(void) { unsigned a = get_u8(); return a | get_u8() << 8; }
static uint32_t get_u32(void)
{
    uint32_t a = get_u8();
    a |= (uint32_t) get_u8() << 8;
    a |= (uint32_t) get_u8() << 16;
    a |= (uint32_t) get_u8() << 24;
    return a;
}
static uint64_t get_u64(void) { uint64_t a = get_u32(); return a | (uint64_t) get_u32() << 32; }
static void *get_ref(void) { return (void *) (uintptr_t) get_u32(); }

/* A program that is a Wimp task outside a TaskWindow (GNU Octave's desktop)
   must let other tasks run while it waits, or the server (a task of its
   own) never gets the processor to answer. It gives a hook that polls the
   Wimp once; with one set, the socket is non-blocking and every wait calls
   it. Without one, waits block (fine in a TaskWindow). */
static void (*wait_hook)(void);
/* (1.3) the same, told how long this wait has lasted (centiseconds, from
   when the request was sent or the server was started), so it can rest
   (Wimp_PollIdle with a deadline) once a wait is a long one */
static void (*wait_hook2)(unsigned waited_cs);
static unsigned wait_start;

static unsigned now_cs(void)
{
#ifndef JDKLINK_HOST
    unsigned t;
    _swix(OS_ReadMonotonicTime, _OUT(0), &t);
    return t;
#else
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (unsigned) (ts.tv_sec * 100 + ts.tv_nsec / 10000000L);
#endif
}

/* (1.5) a trace of the connecting steps, when JDKLink$Trace (or
   JDKLINK_TRACE) names a file: one line each, with the monotonic time */
static FILE *trace_f;
static int trace_on = -1;
static void trace(const char *fmt, ...)
{
    va_list a;
    if (trace_on < 0) {
        const char *t = getenv("JDKLink$Trace");
        if (t == NULL || !*t) t = getenv("JDKLINK_TRACE");
        trace_f = (t && *t) ? fopen(t, "a") : NULL;
        trace_on = trace_f != NULL;
    }
    if (!trace_on) return;
    fprintf(trace_f, "%u ", now_cs());
    va_start(a, fmt);
    vfprintf(trace_f, fmt, a);
    va_end(a);
    fputc('\n', trace_f);
    fflush(trace_f);
}

static void call_hook(void)
{
    if (wait_hook2) wait_hook2(now_cs() - wait_start);
    else if (wait_hook) wait_hook();
}

/* The server's wake-up word (RISC OS): written after each request, so the
   Wimp gives the server's task its turn at once (OpenJDK$LinkWord holds its
   address; servers before port build 50 have none). */
static volatile int *link_word;
static void wake_server(void) { if (link_word) *link_word = 1; }

static void wait_a_moment(void)
{
    if (wait_hook || wait_hook2) {
        call_hook();
    } else {
        struct timespec t = { 0, 10000000L };
        nanosleep(&t, NULL);
    }
}

static void set_nonblocking(int fd)
{
    int on = 1;
    if (fd >= 0 && (wait_hook || wait_hook2)) ioctl(fd, FIONBIO, &on);
}

EXPORT void jdklink_set_wait_hook(void (*hook)(void))
{
    wait_hook = hook;
    set_nonblocking(L.fd);
}

/** (1.3) As jdklink_set_wait_hook, but the hook is told how long the
    current wait has lasted, in centiseconds; it takes the place of a hook
    set with jdklink_set_wait_hook. */
EXPORT void jdklink_set_wait_hook2(void (*hook)(unsigned waited_cs))
{
    wait_hook2 = hook;
    set_nonblocking(L.fd);
}

/** (1.3) Non-zero once the connection to the server is lost (it was quit,
    or stopped): calls then fail until DestroyJavaVM and a new
    JNI_CreateJavaVM. */
EXPORT int jdklink_lost(void)
{
    return L.broken;
}

static int write_all(const void *p, size_t n)
{
    const char *c = p;
    while (n) {
        ssize_t w = send(L.fd, c, n, 0);
        if (w < 0) {
            if (errno == EINTR) continue;
            if (errno == EWOULDBLOCK || errno == EAGAIN) { wait_a_moment(); continue; }
            return -1;
        }
        c += w;
        n -= (size_t) w;
    }
    return 0;
}
static int read_all(void *p, size_t n)
{
    char *c = p;
    while (n) {
        ssize_t r = recv(L.fd, c, n, 0);
        if (r < 0) {
            if (errno == EINTR) continue;
            if (errno == EWOULDBLOCK || errno == EAGAIN) { wait_a_moment(); continue; }
            return -1;
        }
        if (r == 0) return -1;
        c += r;
        n -= (size_t) r;
    }
    return 0;
}

/* A request: begin() locks and starts it, rpc() sends it and reads the
   reply (returns 0, or -1 if the operation raised an exception or the
   server is gone), end() unlocks. */
static void begin(int op)
{
    pthread_mutex_lock(&L.mu);
    L.on = 0;
    put_u32(0);                 /* length, filled in by rpc */
    put_u8(op);
}

static int rpc(void)
{
    unsigned char h[5];
    uint32_t n;
    L.in_len = L.ip = 0;
    if (L.fd < 0 || L.broken) goto gone;
    n = (uint32_t) (L.on - 4);
    L.out[0] = n; L.out[1] = n >> 8; L.out[2] = n >> 16; L.out[3] = n >> 24;
    wait_start = now_cs();
    if (write_all(L.out, L.on) < 0) goto gone;
    wake_server();
    if (read_all(h, 5) < 0) goto gone;
    n = (uint32_t) h[0] | (uint32_t) h[1] << 8 | (uint32_t) h[2] << 16 | (uint32_t) h[3] << 24;
    if (n < 1) goto gone;
    n--;
    if (n > L.icap) {
        L.in = realloc(L.in, n);
        if (L.in == NULL) { fprintf(stderr, "jdklink: out of memory\n"); abort(); }
        L.icap = n;
    }
    if (n && read_all(L.in, n) < 0) goto gone;
    L.in_len = n;
    if (h[4] & 1) {
        L.exc = 1;
        return -1;
    }
    return 0;
gone:
    if (!L.broken) {
        set_error("Java's link server was quit, or stopped: the program can start it again (DestroyJavaVM, then JNI_CreateJavaVM)");
        fprintf(stderr, "jdklink: the connection to Java (JDKLink's server) is lost\n");
    }
    L.broken = 1;
    return -1;
}

static void end(void) { pthread_mutex_unlock(&L.mu); }

/* ---- local reference frames (PushLocalFrame/PopLocalFrame) ---- */

typedef struct frame { struct frame *up; uint32_t *refs; int n, cap; } frame;
static frame *frames;

static void *local(void *h)
{
    frame *f = frames;
    if (h != NULL && f != NULL) {
        if (f->n == f->cap) {
            f->cap = f->cap ? f->cap * 2 : 32;
            f->refs = realloc(f->refs, f->cap * sizeof *f->refs);
        }
        if (f->refs) f->refs[f->n++] = (uint32_t) (uintptr_t) h;
    }
    return h;
}

/* ---- method and field IDs ---- */

typedef struct member {
    struct member *next;
    uint32_t id;
    char isstatic;
    char rt;                    /* method: return type letter; field: its type */
    char *args;                 /* method: one letter an argument ('L' for objects) */
    int nargs;
} member;
static member *members;

static char letter(char c) { return c == '[' ? 'L' : c; }

static member *find_member(uint32_t id, const char *sig, int isstatic, int field)
{
    member *m;
    const char *p;
    for (m = members; m; m = m->next)
        if (m->id == id) return m;
    m = calloc(1, sizeof *m);
    if (m == NULL) return NULL;
    m->id = id;
    m->isstatic = (char) isstatic;
    if (field) {
        m->rt = letter(sig[0]);
    } else {
        m->args = malloc(strlen(sig) + 1);
        p = sig + 1;
        while (*p && *p != ')') {
            char c = *p;
            while (*p == '[') p++;
            if (*p == 'L') p = strchr(p, ';');
            if (p == NULL) break;
            p++;
            m->args[m->nargs++] = letter(c);
        }
        m->rt = (p && *p == ')') ? letter(p[1]) : 'V';
    }
    m->next = members;
    members = m;
    return m;
}

/* ---- JNIEnv and JavaVM ---- */

static const struct JNINativeInterface_ functions;
static const struct JNIInvokeInterface_ invoke;
static JNIEnv env = &functions;
static JavaVM vm = &invoke;
static int created;

/* ---- classes ---- */

static jint JNICALL GetVersion(JNIEnv *e) { (void) e; return L.jni_version; }

static jclass JNICALL DefineClass(JNIEnv *e, const char *name, jobject loader, const jbyte *buf, jsize len)
{
    void *r = NULL;
    (void) e;
    begin(DEFINE_CLASS);
    put_str(name);
    put_ref(loader);
    put_bytes(buf, (size_t) len);
    if (rpc() == 0) r = local(get_ref());
    end();
    return r;
}

/* ---- (1.4) caches: classes by name, member IDs by (class, name, signature) ----
   Each JNI call is a round trip, and programs such as GNU Octave look the
   same classes and members up again and again. A class found by name stays
   the same class for the connection (one class loader), and the server gives
   a member the same ID every time, so both are kept here: FindClass returns
   a global reference it keeps (DeleteLocalRef on it does nothing), and the
   Get*ID calls on such a class are answered without asking the server.
   Emptied by DestroyJavaVM; JDKLink$NoCache (or JDKLINK_NOCACHE) turns it off. */
typedef struct { char *name; void *cls; } class_entry;
typedef struct { void *cls; char *name, *sig; int isstatic, field; void *id; } member_entry;
static pthread_mutex_t cache_mu = PTHREAD_MUTEX_INITIALIZER;
static class_entry *ccache;
static int nccache, cccache;
static member_entry *mcache;
static int nmcache, cmcache;
static int cache_off = -1;

static int caching(void)
{
    if (cache_off < 0)
        cache_off = getenv("JDKLink$NoCache") != NULL || getenv("JDKLINK_NOCACHE") != NULL;
    return !cache_off;
}

static int cached_class_handle(const void *o)
{
    int i, r = 0;
    pthread_mutex_lock(&cache_mu);
    for (i = 0; i < nccache && !r; i++) r = ccache[i].cls == o;
    pthread_mutex_unlock(&cache_mu);
    return r;
}

static void cache_clear(void)
{
    int i;
    pthread_mutex_lock(&cache_mu);
    for (i = 0; i < nccache; i++) free(ccache[i].name);
    for (i = 0; i < nmcache; i++) { free(mcache[i].name); free(mcache[i].sig); }
    nccache = nmcache = 0;
    pthread_mutex_unlock(&cache_mu);
}

static void *new_ref(const void *o, int kind);
static void delete_ref(const void *o);

static jclass JNICALL FindClass(JNIEnv *e, const char *name)
{
    void *r = NULL, *g;
    int i;
    (void) e;
    if (name != NULL && caching()) {
        pthread_mutex_lock(&cache_mu);
        for (i = 0; i < nccache; i++)
            if (strcmp(ccache[i].name, name) == 0) { r = ccache[i].cls; break; }
        pthread_mutex_unlock(&cache_mu);
        if (r) return r;
    }
    begin(FIND_CLASS);
    put_str(name);
    if (rpc() == 0) r = get_ref();
    end();
    if (r == NULL || name == NULL || !caching()) return local(r);
    /* keep it: a global reference in place of the local one */
    g = new_ref(r, 2);
    if (g == NULL) return local(r);
    delete_ref(r);
    pthread_mutex_lock(&cache_mu);
    if (nccache == cccache) {
        cccache = cccache ? cccache * 2 : 32;
        ccache = realloc(ccache, cccache * sizeof *ccache);
    }
    ccache[nccache].name = strdup(name);
    ccache[nccache].cls = g;
    nccache++;
    pthread_mutex_unlock(&cache_mu);
    return g;
}

static jmethodID from_reflected(int op, jobject o, int field)
{
    member *m = NULL;
    begin(op);
    put_ref(o);
    if (rpc() == 0) {
        uint32_t id = get_u32();
        int st = get_u8();
        uint32_t n = get_u32();
        char *sig = malloc(n + 1);
        if (sig) {
            memcpy(sig, L.in + L.ip, n);
            sig[n] = 0;
            m = find_member(id, sig, st, field);
            free(sig);
        }
    }
    end();
    return (jmethodID) m;
}
static jmethodID JNICALL FromReflectedMethod(JNIEnv *e, jobject m) { (void) e; return from_reflected(FROM_REFLECTED_METHOD, m, 0); }
static jfieldID JNICALL FromReflectedField(JNIEnv *e, jobject f) { (void) e; return (jfieldID) from_reflected(FROM_REFLECTED_FIELD, f, 1); }

static jobject to_reflected(int op, jclass c, void *id)
{
    void *r = NULL;
    begin(op);
    put_ref(c);
    put_u32(id ? ((member *) id)->id : 0);
    if (rpc() == 0) r = local(get_ref());
    end();
    return r;
}
static jobject JNICALL ToReflectedMethod(JNIEnv *e, jclass c, jmethodID m, jboolean st) { (void) e; (void) st; return to_reflected(TO_REFLECTED_METHOD, c, m); }
static jobject JNICALL ToReflectedField(JNIEnv *e, jclass c, jfieldID f, jboolean st) { (void) e; (void) st; return to_reflected(TO_REFLECTED_FIELD, c, f); }

static void *one_ref_op(int op, const void *a)
{
    void *r = NULL;
    begin(op);
    put_ref(a);
    if (rpc() == 0) r = local(get_ref());
    end();
    return r;
}
static jclass JNICALL GetSuperclass(JNIEnv *e, jclass c) { (void) e; return one_ref_op(GET_SUPERCLASS, c); }
static jclass JNICALL GetObjectClass(JNIEnv *e, jobject o) { (void) e; return one_ref_op(GET_OBJECT_CLASS, o); }
static jobject JNICALL GetModule(JNIEnv *e, jclass c) { (void) e; return one_ref_op(GET_MODULE, c); }

static jboolean two_ref_test(int op, const void *a, const void *b)
{
    jboolean r = JNI_FALSE;
    begin(op);
    put_ref(a);
    put_ref(b);
    if (rpc() == 0) r = (jboolean) get_u8();
    end();
    return r;
}
static jboolean JNICALL IsAssignableFrom(JNIEnv *e, jclass a, jclass b) { (void) e; return two_ref_test(IS_ASSIGNABLE, a, b); }
static jboolean JNICALL IsInstanceOf(JNIEnv *e, jobject o, jclass c) { (void) e; return two_ref_test(IS_INSTANCE_OF, o, c); }
static jboolean JNICALL IsSameObject(JNIEnv *e, jobject a, jobject b)
{
    (void) e;
    if (a == b) return JNI_TRUE;
    if (a == NULL || b == NULL) return two_ref_test(IS_SAME, a, b);
    return two_ref_test(IS_SAME, a, b);
}

/* ---- exceptions ---- */

static jint JNICALL Throw(JNIEnv *e, jthrowable t)
{
    (void) e;
    begin(THROW);
    put_ref(t);
    rpc();
    L.exc = 1;
    end();
    return 0;
}

static jint JNICALL ThrowNew(JNIEnv *e, jclass c, const char *msg)
{
    (void) e;
    begin(THROW_NEW);
    put_ref(c);
    put_str(msg);
    rpc();
    L.exc = 1;
    end();
    return 0;
}

static jthrowable JNICALL ExceptionOccurred(JNIEnv *e)
{
    void *r = NULL;
    (void) e;
    if (!L.exc) return NULL;
    begin(EXC_OCCURRED);
    if (rpc() == 0) r = local(get_ref());
    end();
    return r;
}

static void JNICALL ExceptionDescribe(JNIEnv *e)
{
    (void) e;
    if (!L.exc) return;
    begin(EXC_DESCRIBE);
    if (rpc() == 0) {
        uint32_t n = get_u32();
        fprintf(stderr, "%.*s", (int) n, (const char *) L.in + L.ip);
    }
    L.exc = 0;
    end();
}

static void JNICALL ExceptionClear(JNIEnv *e)
{
    (void) e;
    begin(EXC_CLEAR);
    rpc();
    L.exc = 0;
    end();
}

static jboolean JNICALL ExceptionCheck(JNIEnv *e) { (void) e; return L.exc ? JNI_TRUE : JNI_FALSE; }

static void JNICALL FatalError(JNIEnv *e, const char *msg)
{
    (void) e;
    fprintf(stderr, "jdklink: fatal error: %s\n", msg ? msg : "");
    exit(1);
}

/* ---- references ---- */

static void *new_ref(const void *o, int kind)
{
    void *r = NULL;
    if (o == NULL) return NULL;
    begin(NEW_REF);
    put_ref(o);
    put_u8(kind);
    if (rpc() == 0) r = get_ref();
    end();
    return r;
}

static void delete_ref(const void *o)
{
    if (o == NULL) return;
    if (cached_class_handle(o)) return;     /* (1.4) a cached class: kept */
    begin(DELETE_REF);
    put_ref(o);
    rpc();
    end();
}

static jobject JNICALL NewGlobalRef(JNIEnv *e, jobject o) { (void) e; return new_ref(o, 2); }
static void JNICALL DeleteGlobalRef(JNIEnv *e, jobject o) { (void) e; delete_ref(o); }
static void JNICALL DeleteLocalRef(JNIEnv *e, jobject o) { (void) e; delete_ref(o); }
static jobject JNICALL NewLocalRef(JNIEnv *e, jobject o) { (void) e; return local(new_ref(o, 1)); }
static jweak JNICALL NewWeakGlobalRef(JNIEnv *e, jobject o) { (void) e; return new_ref(o, 3); }
static void JNICALL DeleteWeakGlobalRef(JNIEnv *e, jweak o) { (void) e; delete_ref(o); }

static jobjectRefType JNICALL GetObjectRefType(JNIEnv *e, jobject o)
{
    jint r = 0;
    (void) e;
    if (o == NULL) return JNIInvalidRefType;
    begin(GET_REF_TYPE);
    put_ref(o);
    if (rpc() == 0) r = (jint) get_u32();
    end();
    return (jobjectRefType) r;
}

static jint JNICALL EnsureLocalCapacity(JNIEnv *e, jint n) { (void) e; (void) n; return 0; }

static jint JNICALL PushLocalFrame(JNIEnv *e, jint n)
{
    frame *f = calloc(1, sizeof *f);
    (void) e; (void) n;
    if (f == NULL) return JNI_ENOMEM;
    pthread_mutex_lock(&L.mu);
    f->up = frames;
    frames = f;
    pthread_mutex_unlock(&L.mu);
    return 0;
}

static jobject JNICALL PopLocalFrame(JNIEnv *e, jobject result)
{
    frame *f;
    void *keep = NULL;
    int i;
    (void) e;
    pthread_mutex_lock(&L.mu);
    f = frames;
    if (f) frames = f->up;
    pthread_mutex_unlock(&L.mu);
    if (f == NULL) return result;
    if (result) keep = new_ref(result, 1);     /* a new local ref in the frame below */
    for (i = 0; i < f->n; i++) delete_ref((void *) (uintptr_t) f->refs[i]);
    free(f->refs);
    free(f);
    return local(keep);
}

/* ---- objects, methods and fields ---- */

static jobject JNICALL AllocObject(JNIEnv *e, jclass c)
{
    (void) e;
    return one_ref_op(ALLOC_OBJECT, c);
}

static void *get_id(int op, jclass c, const char *name, const char *sig, int isstatic, int field)
{
    member *m = NULL;
    int i, keep = c != NULL && name != NULL && sig != NULL && caching() && cached_class_handle(c);
    if (keep) {
        pthread_mutex_lock(&cache_mu);
        for (i = 0; i < nmcache; i++) {
            member_entry *x = &mcache[i];
            if (x->cls == c && x->isstatic == isstatic && x->field == field
                && strcmp(x->name, name) == 0 && strcmp(x->sig, sig) == 0) { m = x->id; break; }
        }
        pthread_mutex_unlock(&cache_mu);
        if (m) return m;
    }
    begin(op);
    put_ref(c);
    put_str(name);
    put_str(sig);
    put_u8(isstatic);
    if (rpc() == 0) m = find_member(get_u32(), sig, isstatic, field);
    end();
    if (m && keep) {
        pthread_mutex_lock(&cache_mu);
        if (nmcache == cmcache) {
            cmcache = cmcache ? cmcache * 2 : 64;
            mcache = realloc(mcache, cmcache * sizeof *mcache);
        }
        mcache[nmcache].cls = (void *) c;
        mcache[nmcache].name = strdup(name);
        mcache[nmcache].sig = strdup(sig);
        mcache[nmcache].isstatic = isstatic;
        mcache[nmcache].field = field;
        mcache[nmcache].id = m;
        nmcache++;
        pthread_mutex_unlock(&cache_mu);
    }
    return m;
}
static jmethodID JNICALL GetMethodID(JNIEnv *e, jclass c, const char *n, const char *s) { (void) e; return get_id(GET_METHOD_ID, c, n, s, 0, 0); }
static jmethodID JNICALL GetStaticMethodID(JNIEnv *e, jclass c, const char *n, const char *s) { (void) e; return get_id(GET_METHOD_ID, c, n, s, 1, 0); }
static jfieldID JNICALL GetFieldID(JNIEnv *e, jclass c, const char *n, const char *s) { (void) e; return get_id(GET_FIELD_ID, c, n, s, 0, 1); }
static jfieldID JNICALL GetStaticFieldID(JNIEnv *e, jclass c, const char *n, const char *s) { (void) e; return get_id(GET_FIELD_ID, c, n, s, 1, 1); }

static void put_value(char t, jvalue v)
{
    switch (t) {
    case 'Z': put_u8(v.z); break;
    case 'B': put_u8((unsigned char) v.b); break;
    case 'C': put_u16(v.c); break;
    case 'S': put_u16((unsigned short) v.s); break;
    case 'I': put_u32((uint32_t) v.i); break;
    case 'J': put_u64((uint64_t) v.j); break;
    case 'F': { uint32_t u; memcpy(&u, &v.f, 4); put_u32(u); break; }
    case 'D': { uint64_t u; memcpy(&u, &v.d, 8); put_u64(u); break; }
    default:  put_ref(v.l); break;
    }
}

static jvalue get_value(char t)
{
    jvalue v;
    memset(&v, 0, sizeof v);
    switch (t) {
    case 'V': break;
    case 'Z': v.z = (jboolean) get_u8(); break;
    case 'B': v.b = (jbyte) get_u8(); break;
    case 'C': v.c = (jchar) get_u16(); break;
    case 'S': v.s = (jshort) get_u16(); break;
    case 'I': v.i = (jint) get_u32(); break;
    case 'J': v.j = (jlong) get_u64(); break;
    case 'F': { uint32_t u = get_u32(); memcpy(&v.f, &u, 4); break; }
    case 'D': { uint64_t u = get_u64(); memcpy(&v.d, &u, 8); break; }
    default:  v.l = local(get_ref()); break;
    }
    return v;
}

/* the arguments of a varargs call, in jvalues (C promotes the small types) */
static jvalue *va_values(const member *m, va_list a, jvalue *small)
{
    jvalue *v = m->nargs <= 8 ? small : malloc(m->nargs * sizeof *v);
    int i;
    if (v == NULL) return NULL;
    for (i = 0; i < m->nargs; i++) {
        switch (m->args[i]) {
        case 'Z': v[i].z = (jboolean) va_arg(a, int); break;
        case 'B': v[i].b = (jbyte) va_arg(a, int); break;
        case 'C': v[i].c = (jchar) va_arg(a, int); break;
        case 'S': v[i].s = (jshort) va_arg(a, int); break;
        case 'I': v[i].i = va_arg(a, jint); break;
        case 'J': v[i].j = va_arg(a, jlong); break;
        case 'F': v[i].f = (jfloat) va_arg(a, double); break;
        case 'D': v[i].d = va_arg(a, double); break;
        default:  v[i].l = va_arg(a, jobject); break;
        }
    }
    return v;
}

static jvalue call(int kind, const void *target, jmethodID id, const jvalue *args)
{
    const member *m = (const member *) id;
    jvalue r;
    int i;
    char rt;
    memset(&r, 0, sizeof r);
    if (m == NULL) return r;
    rt = kind == K_NEW ? 'L' : m->rt;
    begin(CALL);
    put_u8(kind);
    put_ref(target);
    put_u32(m->id);
    for (i = 0; i < m->nargs; i++) put_value(m->args[i], args[i]);
    if (rpc() == 0) r = get_value(rt);
    end();
    return r;
}

static jvalue call_v(int kind, const void *target, jmethodID id, va_list a)
{
    jvalue small[8], *v, r;
    memset(small, 0, sizeof small);
    if (id == NULL) { memset(&r, 0, sizeof r); return r; }
    v = va_values((const member *) id, a, small);
    r = call(kind, target, id, v);
    if (v != small) free(v);
    return r;
}

static jobject JNICALL NewObjectA(JNIEnv *e, jclass c, jmethodID id, const jvalue *a) { (void) e; return call(K_NEW, c, id, a).l; }
static jobject JNICALL NewObjectV(JNIEnv *e, jclass c, jmethodID id, va_list a) { (void) e; return call_v(K_NEW, c, id, a).l; }
static jobject JNICALL NewObject(JNIEnv *e, jclass c, jmethodID id, ...)
{
    va_list a;
    jobject r;
    (void) e;
    va_start(a, id);
    r = call_v(K_NEW, c, id, a).l;
    va_end(a);
    return r;
}

#define CALLS(Name, T, f) \
static T JNICALL Call##Name##MethodA(JNIEnv *e, jobject o, jmethodID id, const jvalue *a) { (void) e; return (T) call(K_VIRTUAL, o, id, a).f; } \
static T JNICALL Call##Name##MethodV(JNIEnv *e, jobject o, jmethodID id, va_list a) { (void) e; return (T) call_v(K_VIRTUAL, o, id, a).f; } \
static T JNICALL Call##Name##Method(JNIEnv *e, jobject o, jmethodID id, ...) \
{ va_list a; T r; (void) e; va_start(a, id); r = (T) call_v(K_VIRTUAL, o, id, a).f; va_end(a); return r; } \
static T JNICALL CallNonvirtual##Name##MethodA(JNIEnv *e, jobject o, jclass c, jmethodID id, const jvalue *a) { (void) e; (void) c; return (T) call(K_NONVIRTUAL, o, id, a).f; } \
static T JNICALL CallNonvirtual##Name##MethodV(JNIEnv *e, jobject o, jclass c, jmethodID id, va_list a) { (void) e; (void) c; return (T) call_v(K_NONVIRTUAL, o, id, a).f; } \
static T JNICALL CallNonvirtual##Name##Method(JNIEnv *e, jobject o, jclass c, jmethodID id, ...) \
{ va_list a; T r; (void) e; (void) c; va_start(a, id); r = (T) call_v(K_NONVIRTUAL, o, id, a).f; va_end(a); return r; } \
static T JNICALL CallStatic##Name##MethodA(JNIEnv *e, jclass c, jmethodID id, const jvalue *a) { (void) e; return (T) call(K_STATIC, c, id, a).f; } \
static T JNICALL CallStatic##Name##MethodV(JNIEnv *e, jclass c, jmethodID id, va_list a) { (void) e; return (T) call_v(K_STATIC, c, id, a).f; } \
static T JNICALL CallStatic##Name##Method(JNIEnv *e, jclass c, jmethodID id, ...) \
{ va_list a; T r; (void) e; va_start(a, id); r = (T) call_v(K_STATIC, c, id, a).f; va_end(a); return r; }

CALLS(Object, jobject, l)
CALLS(Boolean, jboolean, z)
CALLS(Byte, jbyte, b)
CALLS(Char, jchar, c)
CALLS(Short, jshort, s)
CALLS(Int, jint, i)
CALLS(Long, jlong, j)
CALLS(Float, jfloat, f)
CALLS(Double, jdouble, d)

static void JNICALL CallVoidMethodA(JNIEnv *e, jobject o, jmethodID id, const jvalue *a) { (void) e; call(K_VIRTUAL, o, id, a); }
static void JNICALL CallVoidMethodV(JNIEnv *e, jobject o, jmethodID id, va_list a) { (void) e; call_v(K_VIRTUAL, o, id, a); }
static void JNICALL CallVoidMethod(JNIEnv *e, jobject o, jmethodID id, ...) { va_list a; (void) e; va_start(a, id); call_v(K_VIRTUAL, o, id, a); va_end(a); }
static void JNICALL CallNonvirtualVoidMethodA(JNIEnv *e, jobject o, jclass c, jmethodID id, const jvalue *a) { (void) e; (void) c; call(K_NONVIRTUAL, o, id, a); }
static void JNICALL CallNonvirtualVoidMethodV(JNIEnv *e, jobject o, jclass c, jmethodID id, va_list a) { (void) e; (void) c; call_v(K_NONVIRTUAL, o, id, a); }
static void JNICALL CallNonvirtualVoidMethod(JNIEnv *e, jobject o, jclass c, jmethodID id, ...) { va_list a; (void) e; (void) c; va_start(a, id); call_v(K_NONVIRTUAL, o, id, a); va_end(a); }
static void JNICALL CallStaticVoidMethodA(JNIEnv *e, jclass c, jmethodID id, const jvalue *a) { (void) e; call(K_STATIC, c, id, a); }
static void JNICALL CallStaticVoidMethodV(JNIEnv *e, jclass c, jmethodID id, va_list a) { (void) e; call_v(K_STATIC, c, id, a); }
static void JNICALL CallStaticVoidMethod(JNIEnv *e, jclass c, jmethodID id, ...) { va_list a; (void) e; va_start(a, id); call_v(K_STATIC, c, id, a); va_end(a); }

static jvalue get_field(int isstatic, const void *target, jfieldID id)
{
    const member *m = (const member *) id;
    jvalue r;
    memset(&r, 0, sizeof r);
    if (m == NULL) return r;
    begin(GET_FIELD);
    put_u8(isstatic);
    put_ref(target);
    put_u32(m->id);
    if (rpc() == 0) r = get_value(m->rt);
    end();
    return r;
}

static void set_field(int isstatic, const void *target, jfieldID id, jvalue v)
{
    const member *m = (const member *) id;
    if (m == NULL) return;
    begin(SET_FIELD);
    put_u8(isstatic);
    put_ref(target);
    put_u32(m->id);
    put_value(m->rt, v);
    rpc();
    end();
}

#define FIELDS(Name, T, f) \
static T JNICALL Get##Name##Field(JNIEnv *e, jobject o, jfieldID id) { (void) e; return (T) get_field(0, o, id).f; } \
static T JNICALL GetStatic##Name##Field(JNIEnv *e, jclass c, jfieldID id) { (void) e; return (T) get_field(1, c, id).f; } \
static void JNICALL Set##Name##Field(JNIEnv *e, jobject o, jfieldID id, T v) \
{ jvalue x; (void) e; memset(&x, 0, sizeof x); x.f = v; set_field(0, o, id, x); } \
static void JNICALL SetStatic##Name##Field(JNIEnv *e, jclass c, jfieldID id, T v) \
{ jvalue x; (void) e; memset(&x, 0, sizeof x); x.f = v; set_field(1, c, id, x); }

FIELDS(Object, jobject, l)
FIELDS(Boolean, jboolean, z)
FIELDS(Byte, jbyte, b)
FIELDS(Char, jchar, c)
FIELDS(Short, jshort, s)
FIELDS(Int, jint, i)
FIELDS(Long, jlong, j)
FIELDS(Float, jfloat, f)
FIELDS(Double, jdouble, d)

/* ---- strings ---- */

static jstring JNICALL NewString(JNIEnv *e, const jchar *s, jsize n)
{
    void *r = NULL;
    jsize i;
    (void) e;
    begin(NEW_STRING);
    put_u32((uint32_t) n);
    for (i = 0; i < n; i++) put_u16(s[i]);
    if (rpc() == 0) r = local(get_ref());
    end();
    return r;
}

static jstring JNICALL NewStringUTF(JNIEnv *e, const char *s)
{
    void *r = NULL;
    (void) e;
    if (s == NULL) return NULL;
    begin(NEW_STRING_UTF);
    put_str(s);
    if (rpc() == 0) r = local(get_ref());
    end();
    return r;
}

/* a string's characters, malloc'd (n set to the count) */
static jchar *string_chars(jstring s, jsize *n)
{
    jchar *c = NULL;
    *n = 0;
    begin(GET_STRING_CHARS);
    put_ref(s);
    if (rpc() == 0) {
        jsize i, k = (jsize) get_u32();
        c = malloc((k + 1) * sizeof *c);
        if (c) {
            for (i = 0; i < k; i++) c[i] = (jchar) get_u16();
            c[k] = 0;
            *n = k;
        }
    }
    end();
    return c;
}

/* a string in modified UTF-8, malloc'd and NUL-terminated (n set to its length) */
static char *string_utf(jstring s, jsize *n)
{
    char *c = NULL;
    *n = 0;
    begin(GET_STRING_UTF);
    put_ref(s);
    if (rpc() == 0) {
        uint32_t k = get_u32();
        c = malloc(k + 1);
        if (c) {
            memcpy(c, L.in + L.ip, k);
            c[k] = 0;
            *n = (jsize) k;
        }
    }
    end();
    return c;
}

static jsize JNICALL GetStringLength(JNIEnv *e, jstring s)
{
    jsize n;
    (void) e;
    free(string_chars(s, &n));
    return n;
}
static const jchar *JNICALL GetStringChars(JNIEnv *e, jstring s, jboolean *copy)
{
    jsize n;
    (void) e;
    if (copy) *copy = JNI_TRUE;
    return string_chars(s, &n);
}
static void JNICALL ReleaseStringChars(JNIEnv *e, jstring s, const jchar *c) { (void) e; (void) s; free((void *) c); }
static const jchar *JNICALL GetStringCritical(JNIEnv *e, jstring s, jboolean *copy) { return GetStringChars(e, s, copy); }
static void JNICALL ReleaseStringCritical(JNIEnv *e, jstring s, const jchar *c) { (void) e; (void) s; free((void *) c); }

static jsize JNICALL GetStringUTFLength(JNIEnv *e, jstring s)
{
    jsize n;
    (void) e;
    free(string_utf(s, &n));
    return n;
}
static jlong JNICALL GetStringUTFLengthAsLong(JNIEnv *e, jstring s) { return GetStringUTFLength(e, s); }
static const char *JNICALL GetStringUTFChars(JNIEnv *e, jstring s, jboolean *copy)
{
    jsize n;
    (void) e;
    if (copy) *copy = JNI_TRUE;
    return string_utf(s, &n);
}
static void JNICALL ReleaseStringUTFChars(JNIEnv *e, jstring s, const char *c) { (void) e; (void) s; free((void *) c); }

static void JNICALL GetStringRegion(JNIEnv *e, jstring s, jsize start, jsize len, jchar *buf)
{
    jsize n;
    jchar *c;
    (void) e;
    c = string_chars(s, &n);
    if (c && start >= 0 && len >= 0 && start + len <= n) memcpy(buf, c + start, len * sizeof *c);
    free(c);
}

/* modified UTF-8 of chars [start, start + len) */
static void JNICALL GetStringUTFRegion(JNIEnv *e, jstring s, jsize start, jsize len, char *buf)
{
    jsize n, i;
    jchar *c;
    char *o = buf;
    (void) e;
    c = string_chars(s, &n);
    if (c && start >= 0 && len >= 0 && start + len <= n) {
        for (i = start; i < start + len; i++) {
            jchar x = c[i];
            if (x != 0 && x < 0x80) *o++ = (char) x;
            else if (x < 0x800) { *o++ = (char) (0xC0 | (x >> 6)); *o++ = (char) (0x80 | (x & 0x3F)); }
            else { *o++ = (char) (0xE0 | (x >> 12)); *o++ = (char) (0x80 | ((x >> 6) & 0x3F)); *o++ = (char) (0x80 | (x & 0x3F)); }
        }
    }
    *o = 0;
    free(c);
}

/* ---- arrays ---- */

static jsize JNICALL GetArrayLength(JNIEnv *e, jarray a)
{
    jsize n = 0;
    (void) e;
    begin(ARRAY_LENGTH);
    put_ref(a);
    if (rpc() == 0) n = (jsize) get_u32();
    end();
    return n;
}

static jobjectArray JNICALL NewObjectArray(JNIEnv *e, jsize n, jclass c, jobject init)
{
    void *r = NULL;
    (void) e;
    begin(NEW_OBJECT_ARRAY);
    put_u32((uint32_t) n);
    put_ref(c);
    put_ref(init);
    if (rpc() == 0) r = local(get_ref());
    end();
    return r;
}

static jobject JNICALL GetObjectArrayElement(JNIEnv *e, jobjectArray a, jsize i)
{
    void *r = NULL;
    (void) e;
    begin(GET_OBJ_ELEM);
    put_ref(a);
    put_u32((uint32_t) i);
    if (rpc() == 0) r = local(get_ref());
    end();
    return r;
}

static void JNICALL SetObjectArrayElement(JNIEnv *e, jobjectArray a, jsize i, jobject v)
{
    (void) e;
    begin(SET_OBJ_ELEM);
    put_ref(a);
    put_u32((uint32_t) i);
    put_ref(v);
    rpc();
    end();
}

static int psize(char t) { return t == 'Z' || t == 'B' ? 1 : t == 'C' || t == 'S' ? 2 : t == 'J' || t == 'D' ? 8 : 4; }

static void *new_prim_array(char t, jsize n)
{
    void *r = NULL;
    begin(NEW_PRIM_ARRAY);
    put_u8((unsigned char) t);
    put_u32((uint32_t) n);
    if (rpc() == 0) r = local(get_ref());
    end();
    return r;
}

/* elements travel in the server's little-endian format, as memory holds them here */
static void get_region(const void *a, char t, jsize start, jsize n, void *buf)
{
    begin(GET_ARRAY_REGION);
    put_ref(a);
    put_u8((unsigned char) t);
    put_u32((uint32_t) start);
    put_u32((uint32_t) n);
    if (rpc() == 0 && n > 0) memcpy(buf, L.in + L.ip, (size_t) n * psize(t));
    end();
}

static void set_region(const void *a, char t, jsize start, jsize n, const void *buf)
{
    begin(SET_ARRAY_REGION);
    put_ref(a);
    put_u8((unsigned char) t);
    put_u32((uint32_t) start);
    put_u32((uint32_t) n);
    if (n > 0) {
        oneed((size_t) n * psize(t));
        memcpy(L.out + L.on, buf, (size_t) n * psize(t));
        L.on += (size_t) n * psize(t);
    }
    rpc();
    end();
}

static void *get_elements(const void *a, char t, jboolean *copy)
{
    jsize n = GetArrayLength(&env, (jarray) a);
    void *p = malloc(n ? (size_t) n * psize(t) : 1);
    if (copy) *copy = JNI_TRUE;
    if (p && n) get_region(a, t, 0, n, p);
    return p;
}

static void release_elements(const void *a, char t, void *p, jint mode)
{
    if (p == NULL) return;
    if (mode != JNI_ABORT) {
        jsize n = GetArrayLength(&env, (jarray) a);
        if (n) set_region(a, t, 0, n, p);
    }
    if (mode != JNI_COMMIT) free(p);
}

#define ARRAYS(Name, T, t) \
static T##Array JNICALL New##Name##Array(JNIEnv *e, jsize n) { (void) e; return new_prim_array(t, n); } \
static T *JNICALL Get##Name##ArrayElements(JNIEnv *e, T##Array a, jboolean *copy) { (void) e; return get_elements(a, t, copy); } \
static void JNICALL Release##Name##ArrayElements(JNIEnv *e, T##Array a, T *p, jint mode) { (void) e; release_elements(a, t, p, mode); } \
static void JNICALL Get##Name##ArrayRegion(JNIEnv *e, T##Array a, jsize s, jsize n, T *buf) { (void) e; get_region(a, t, s, n, buf); } \
static void JNICALL Set##Name##ArrayRegion(JNIEnv *e, T##Array a, jsize s, jsize n, const T *buf) { (void) e; set_region(a, t, s, n, buf); }

ARRAYS(Boolean, jboolean, 'Z')
ARRAYS(Byte, jbyte, 'B')
ARRAYS(Char, jchar, 'C')
ARRAYS(Short, jshort, 'S')
ARRAYS(Int, jint, 'I')
ARRAYS(Long, jlong, 'J')
ARRAYS(Float, jfloat, 'F')
ARRAYS(Double, jdouble, 'D')

/* GetPrimitiveArrayCritical doesn't say the type: ask, and remember it for the release */
typedef struct crit { struct crit *next; void *p; const void *a; char t; } crit;
static crit *crits;

static void *JNICALL GetPrimitiveArrayCritical(JNIEnv *e, jarray a, jboolean *copy)
{
    char t = 0;
    void *p;
    crit *c;
    (void) e;
    begin(ARRAY_INFO);
    put_ref(a);
    if (rpc() == 0) t = (char) get_u8();
    end();
    if (t == 0 || t == 'L') return NULL;
    p = get_elements(a, t, copy);
    c = malloc(sizeof *c);
    if (p && c) {
        pthread_mutex_lock(&L.mu);
        c->p = p; c->a = a; c->t = t; c->next = crits; crits = c;
        pthread_mutex_unlock(&L.mu);
    } else free(c);
    return p;
}

static void JNICALL ReleasePrimitiveArrayCritical(JNIEnv *e, jarray a, void *p, jint mode)
{
    crit **pp, *c = NULL;
    (void) e; (void) a;
    pthread_mutex_lock(&L.mu);
    for (pp = &crits; *pp; pp = &(*pp)->next)
        if ((*pp)->p == p) { c = *pp; *pp = c->next; break; }
    pthread_mutex_unlock(&L.mu);
    if (c == NULL) return;
    release_elements(c->a, c->t, p, mode);
    if (mode == JNI_COMMIT) {
        pthread_mutex_lock(&L.mu);
        c->next = crits; crits = c;
        pthread_mutex_unlock(&L.mu);
    } else free(c);
}

/* ---- what can't cross the socket ---- */

static jint JNICALL RegisterNatives(JNIEnv *e, jclass c, const JNINativeMethod *m, jint n)
{
    (void) e; (void) c; (void) m; (void) n;
    return 0;       /* recorded nowhere: Java calling one gets UnsatisfiedLinkError */
}
static jint JNICALL UnregisterNatives(JNIEnv *e, jclass c) { (void) e; (void) c; return 0; }
static jint JNICALL MonitorEnter(JNIEnv *e, jobject o) { (void) e; (void) o; return 0; }
static jint JNICALL MonitorExit(JNIEnv *e, jobject o) { (void) e; (void) o; return 0; }
static jint JNICALL GetJavaVM(JNIEnv *e, JavaVM **p) { (void) e; *p = &vm; return 0; }
static jobject JNICALL NewDirectByteBuffer(JNIEnv *e, void *a, jlong n) { (void) e; (void) a; (void) n; return NULL; }
static void *JNICALL GetDirectBufferAddress(JNIEnv *e, jobject b) { (void) e; (void) b; return NULL; }
static jlong JNICALL GetDirectBufferCapacity(JNIEnv *e, jobject b) { (void) e; (void) b; return -1; }
static jboolean JNICALL IsVirtualThread(JNIEnv *e, jobject o) { (void) e; (void) o; return JNI_FALSE; }

#define N(Name) .Name = Name
#define CALLN(Name) N(Call##Name##Method), N(Call##Name##MethodV), N(Call##Name##MethodA), \
    N(CallNonvirtual##Name##Method), N(CallNonvirtual##Name##MethodV), N(CallNonvirtual##Name##MethodA), \
    N(CallStatic##Name##Method), N(CallStatic##Name##MethodV), N(CallStatic##Name##MethodA)
#define FIELDN(Name) N(Get##Name##Field), N(Set##Name##Field), N(GetStatic##Name##Field), N(SetStatic##Name##Field)
#define ARRAYN(Name) N(New##Name##Array), N(Get##Name##ArrayElements), N(Release##Name##ArrayElements), \
    N(Get##Name##ArrayRegion), N(Set##Name##ArrayRegion)

static const struct JNINativeInterface_ functions = {
    .reserved0 = NULL, .reserved1 = NULL, .reserved2 = NULL, .reserved3 = NULL,
    N(GetVersion), N(DefineClass), N(FindClass), N(FromReflectedMethod), N(FromReflectedField),
    N(ToReflectedMethod), N(GetSuperclass), N(IsAssignableFrom), N(ToReflectedField),
    N(Throw), N(ThrowNew), N(ExceptionOccurred), N(ExceptionDescribe), N(ExceptionClear),
    N(FatalError), N(PushLocalFrame), N(PopLocalFrame), N(NewGlobalRef), N(DeleteGlobalRef),
    N(DeleteLocalRef), N(IsSameObject), N(NewLocalRef), N(EnsureLocalCapacity), N(AllocObject),
    N(NewObject), N(NewObjectV), N(NewObjectA), N(GetObjectClass), N(IsInstanceOf),
    N(GetMethodID), N(GetStaticMethodID), N(GetFieldID), N(GetStaticFieldID),
    CALLN(Object), CALLN(Boolean), CALLN(Byte), CALLN(Char), CALLN(Short), CALLN(Int),
    CALLN(Long), CALLN(Float), CALLN(Double), CALLN(Void),
    FIELDN(Object), FIELDN(Boolean), FIELDN(Byte), FIELDN(Char), FIELDN(Short), FIELDN(Int),
    FIELDN(Long), FIELDN(Float), FIELDN(Double),
    N(NewString), N(GetStringLength), N(GetStringChars), N(ReleaseStringChars),
    N(NewStringUTF), N(GetStringUTFLength), N(GetStringUTFChars), N(ReleaseStringUTFChars),
    N(GetArrayLength), N(NewObjectArray), N(GetObjectArrayElement), N(SetObjectArrayElement),
    ARRAYN(Boolean), ARRAYN(Byte), ARRAYN(Char), ARRAYN(Short), ARRAYN(Int), ARRAYN(Long),
    ARRAYN(Float), ARRAYN(Double),
    N(RegisterNatives), N(UnregisterNatives), N(MonitorEnter), N(MonitorExit), N(GetJavaVM),
    N(GetStringRegion), N(GetStringUTFRegion), N(GetPrimitiveArrayCritical),
    N(ReleasePrimitiveArrayCritical), N(GetStringCritical), N(ReleaseStringCritical),
    N(NewWeakGlobalRef), N(DeleteWeakGlobalRef), N(ExceptionCheck), N(NewDirectByteBuffer),
    N(GetDirectBufferAddress), N(GetDirectBufferCapacity), N(GetObjectRefType), N(GetModule),
    N(IsVirtualThread), N(GetStringUTFLengthAsLong)
};

/* ---- the invocation interface ---- */

static jint JNICALL DestroyJavaVM(JavaVM *v)
{
    (void) v;
    if (L.fd >= 0) {
        /* (1.3) BYE without waiting for the reply: a program may call this
           as it quits, when it no longer lets the desktop run (and the
           server couldn't answer). The frame is 5 bytes; the server logs a
           clean sign-off when it reads it. */
        begin(BYE);
        if (!L.broken) {
            uint32_t n = (uint32_t) (L.on - 4);
            L.out[0] = n; L.out[1] = n >> 8; L.out[2] = n >> 16; L.out[3] = n >> 24;
            (void) send(L.fd, L.out, L.on, 0);
            wake_server();
        }
        close(L.fd);
        L.fd = -1;
        end();
    }
    cache_clear();      /* (1.4) the handles were the connection's */
    created = 0;
    L.exc = 0;
    L.broken = 0;
    return 0;
}

static jint JNICALL AttachCurrentThread(JavaVM *v, void **penv, void *args)
{
    (void) v; (void) args;
    *penv = &env;
    return 0;
}
static jint JNICALL AttachCurrentThreadAsDaemon(JavaVM *v, void **penv, void *args) { return AttachCurrentThread(v, penv, args); }
static jint JNICALL DetachCurrentThread(JavaVM *v) { (void) v; return 0; }

static jint JNICALL GetEnv(JavaVM *v, void **penv, jint version)
{
    (void) v;
    if (!created) { *penv = NULL; return JNI_EDETACHED; }
    if (version > L.jni_version) { *penv = NULL; return JNI_EVERSION; }
    *penv = &env;
    return 0;
}

static const struct JNIInvokeInterface_ invoke = {
    NULL, NULL, NULL, DestroyJavaVM, AttachCurrentThread, DetachCurrentThread, GetEnv,
    AttachCurrentThreadAsDaemon
};

/* ---- finding or starting the server ---- */

static int try_connect(int port)
{
    struct sockaddr_in a;
    int fd, one = 1;
    if (port <= 0 || port > 65535) return -1;
    fd = socket(AF_INET, SOCK_STREAM, 0);
    if (fd < 0) return -1;
    memset(&a, 0, sizeof a);
    a.sin_family = AF_INET;
    a.sin_port = htons((unsigned short) port);
    a.sin_addr.s_addr = htonl(INADDR_LOOPBACK);
    if (wait_hook || wait_hook2) {
        /* (1.5) never wait inside connect() without letting the desktop run */
        unsigned t0 = now_cs();
        int on = 1, err = 0;
        socklen_t el = sizeof err;
        ioctl(fd, FIONBIO, &on);
        if (connect(fd, (struct sockaddr *) &a, sizeof a) < 0) {
            if (errno != EINPROGRESS && errno != EWOULDBLOCK && errno != EALREADY) {
                trace("connect %d: refused (errno %d)", port, errno);
                close(fd);
                return -1;
            }
            for (;;) {
                fd_set w;
                struct timeval tv = { 0, 0 };
                FD_ZERO(&w);
                FD_SET(fd, &w);
                if (select(fd + 1, NULL, &w, NULL, &tv) > 0) break;
                if (now_cs() - t0 > 300) {
                    trace("connect %d: no answer in 3 s", port);
                    close(fd);
                    return -1;
                }
                call_hook();
            }
            if (getsockopt(fd, SOL_SOCKET, SO_ERROR, &err, &el) < 0 || err != 0) {
                trace("connect %d: failed (error %d)", port, err);
                close(fd);
                return -1;
            }
        }
        trace("connect %d: connected in %u cs", port, now_cs() - t0);
    } else if (connect(fd, (struct sockaddr *) &a, sizeof a) < 0) {
        trace("connect %d: refused (errno %d)", port, errno);
        close(fd);
        return -1;
    } else {
        trace("connect %d: connected", port);
    }
    setsockopt(fd, IPPROTO_TCP, TCP_NODELAY, &one, sizeof one);
    return fd;
}

#ifndef JDKLINK_HOST
static void sleep_cs(int cs)
{
    struct timespec t;
    t.tv_sec = cs / 100;
    t.tv_nsec = (long) (cs % 100) * 10000000L;
    nanosleep(&t, NULL);
}
#endif

#ifdef JDKLINK_HOST

static int connect_server(const JavaVMInitArgs *args)
{
    const char *p = getenv("JDKLINK_PORT");
    int fd;
    (void) args;
    if (p == NULL) { set_error("JDKLINK_PORT isn't set"); return -1; }
    fd = try_connect(atoi(p));
    if (fd < 0) set_error("JDKLink's server isn't answering on port %s", p);
    return fd;
}

static void add_class_path_entry(const char *p, size_t n, char ***v, int *count)
{
    char *s = malloc(n + 1);
    if (s == NULL) return;
    memcpy(s, p, n);
    s[n] = 0;
    *v = realloc(*v, (*count + 1) * sizeof **v);
    (*v)[(*count)++] = s;
}
#define CP_SEP ":"
static void find_link_word(void) { }

static void client_identity(char *name, size_t len, int *handle)
{
    *handle = 0;
    snprintf(name, len, "%s", program_invocation_short_name);
}

#else /* RISC OS */

static int read_var(const char *name, char *buf, int len)
{
    int n = 0;
    _kernel_oserror *e = _swix(OS_ReadVarVal, _INR(0, 4) | _OUT(2), name, buf, len - 1, 0, 3, &n);
    if (e || n <= 0) { buf[0] = 0; return 0; }
    buf[n] = 0;
    return n;
}

static void set_var(const char *name, const char *value)
{
    _swix(OS_SetVarVal, _INR(0, 4), name, value, strlen(value), 0, 0);
}

/* Arguments for the server's java, in an argument file: the program's
   options (not the class path, which each connection gives), then the
   server. */
static int write_args(const JavaVMInitArgs *args, int port)
{
    FILE *f;
    int i;
    mkdir("/<Wimp$ScrapDir>/OpenJDK", 0777);
    f = fopen("/<Wimp$ScrapDir>/OpenJDK/LinkArgs", "w");
    if (f == NULL) {
        set_error("can't write <Wimp$ScrapDir>.OpenJDK.LinkArgs for Java");
        return -1;
    }
    if (args) {
        for (i = 0; i < args->nOptions; i++) {
            const char *o = args->options[i].optionString;
            if (o == NULL || o[0] != '-') continue;            /* vfprintf, exit, abort hooks */
            if (strncmp(o, "-Djava.class.path=", 18) == 0) continue;
            if (strncmp(o, "-Djava.library.path=", 20) == 0) continue;
            fprintf(f, "%s\n", o);
        }
    }
    fprintf(f, "-Driscos.task=early\n-Driscos.taskname=OpenJDKLink\n--enable-native-access=ALL-UNNAMED\n");
    {
        /* (1.2) how long the server stays after the last program goes */
        char lv[16];
        if (read_var("OpenJDK$LinkLinger", lv, sizeof lv) > 0 && lv[strspn(lv, "0123456789")] == 0)
            fprintf(f, "-Djdklink.linger=%s\n", lv);
    }
    fprintf(f, "-cp\n<OpenJDK$Dir>.lib.jdklink/jar\nriscos.jdklink.Server\n%d\n", port);
    fclose(f);
    return 0;
}

/* CS centiseconds, letting other tasks (the server) run */
static void wait_cs(unsigned cs)
{
    if (wait_hook || wait_hook2) {
        unsigned t0 = now_cs();
        do {
            call_hook();
        } while (now_cs() - t0 < cs);
    } else {
        sleep_cs(cs);
    }
}

/* (1.5) a number a running server wrote in its Link_status ("port=", "word=") */
static unsigned long status_value(const char *key)
{
    char line[64];
    unsigned long v = 0;
    size_t n = strlen(key);
    FILE *f = fopen("/<Wimp$ScrapDir>/OpenJDK/Link_status", "r");
    if (f == NULL) return 0;
    while (fgets(line, sizeof line, f))
        if (strncmp(line, key, n) == 0) { v = strtoul(line + n, NULL, 10); break; }
    fclose(f);
    return v;
}
static int status_port(void) { return (int) status_value("port="); }

/* A server already running: on OpenJDK$LinkPort, or (if that's missing or
   stale) on the port its Link_status names, which then goes back in
   OpenJDK$LinkPort. */
static int try_running_server(void)
{
    char buf[32];
    int fd, p = 0, sp;
    if (read_var("OpenJDK$LinkPort", buf, sizeof buf) > 0) {
        p = atoi(buf);
        fd = try_connect(p);
        if (fd >= 0) return fd;
    }
    sp = status_port();
    if (sp > 0 && sp != p) {
        fd = try_connect(sp);
        if (fd >= 0) {
            unsigned long w = status_value("word=");
            snprintf(buf, sizeof buf, "%d", sp);
            set_var("OpenJDK$LinkPort", buf);
            if (w >= 0x1000 && read_var("OpenJDK$LinkWord", buf, sizeof buf) == 0) {
                snprintf(buf, sizeof buf, "%lu", w);
                set_var("OpenJDK$LinkWord", buf);
            }
            trace("found the server on port %d (its Link_status)", sp);
            return fd;
        }
    }
    return -1;
}

/* Is a task called OpenJDKLink running (a server, perhaps still quitting)? */
static int server_task_present(void)
{
    int buf[64], next = 0, end, *p;
    do {
        if (_swix(0x42681 /* TaskManager_EnumerateTasks */, _INR(0, 2) | _OUT(0) | _OUT(1),
                  next, buf, (int) sizeof buf, &next, &end) != NULL)
            return 0;
        for (p = buf; p + 4 <= (int *) end; p += 4)
            if (p[1] != 0 && strncmp((const char *) p[1], "OpenJDKLink", 11) == 0
                && ((const char *) p[1])[11] < 32)
                return 1;
    } while (next >= 0);
    return 0;
}

static int connect_server(const JavaVMInitArgs *args)
{
    char buf[256];
    int fd, port, i;
    _kernel_oserror *e;

    wait_start = now_cs();

    if (read_var("OpenJDK$Dir", buf, sizeof buf) == 0) {
        set_error("Java needs !OpenJDK: install it, or open the directory that holds it, then try again");
        return -1;
    }
    trace("JNI_CreateJavaVM: connecting (libjdklink %s)", JDKLINK_VERSION);
    /* a server already running */
    fd = try_running_server();
    if (fd >= 0) return fd;
    /* (1.5) Never a second server while an OpenJDKLink task exists: it
       would fail on the first one's open Link files, and its "Cannot open
       ... for I/O redirection" window stopped the desktop. Wait up to 15 s
       for it to answer (or to go: one still quitting), else say so. */
    for (i = 0; i < 150 && server_task_present(); i++) {
        if (i == 0) trace("an OpenJDKLink is running but didn't answer: waiting");
        wait_cs(10);
        fd = try_running_server();
        if (fd >= 0) return fd;
    }
    if (server_task_present()) {
        trace("still not answering after 15 s: not starting another");
        set_error("Java's link server (OpenJDKLink) is running but isn't answering: quit it (from the Task Manager, or !OpenJDK's menu) and try again");
        return -1;
    }
    /* start one, on a port of its own */
    port = 40000 + (int) (time(NULL) % 20000);
    if (write_args(args, port) < 0) return -1;
    snprintf(buf, sizeof buf, "%d", port);
    set_var("OpenJDK$LinkPort", buf);
    trace("starting a server on port %d", port);
    e = _swix(Wimp_StartTask, _IN(0), "Run <OpenJDK$Dir>.LinkServer");
    trace("Wimp_StartTask: %s", e ? e->errmess : "started");
    if (e) {
        set_error("can't start Java's link server: %s", e->errmess);
        return -1;
    }
    /* Java takes a few seconds to start (longer the first time) */
    for (i = 0; i < 600; i++) {
        fd = try_connect(port);
        if (fd >= 0) return fd;
        wait_cs(10);
    }
    trace("the new server didn't answer in 60 s");
    set_error("Java's link server didn't answer: see the Link files in <Wimp$ScrapDir>.OpenJDK");
    return -1;
}

/* class path entries go to the server as Unix-style names */
static void add_class_path_entry(const char *p, size_t n, char ***v, int *count)
{
    char *s = malloc(n + 1), *u;
    if (s == NULL) return;
    memcpy(s, p, n);
    s[n] = 0;
    if (s[0] != '/' && (strchr(s, '$') || strchr(s, ':') || s[0] == '<')) {
        u = malloc(1024);
        if (u && __unixify_std(s, u, 1024, 0)) { free(s); s = u; }
        else free(u);
    }
    *v = realloc(*v, (*count + 1) * sizeof **v);
    (*v)[(*count)++] = s;
}
#define CP_SEP ";"

static void find_link_word(void)
{
    char buf[32];
    link_word = NULL;
    if (read_var("OpenJDK$LinkWord", buf, sizeof buf) > 0) {
        unsigned long a = strtoul(buf, NULL, 10);
        if (a >= 0x1000) link_word = (volatile int *) a;
    }
}

/* Who this program is, for the server's list and log: its Wimp task's
   name and handle (a TaskWindow's, in a TaskWindow), else its own name. */
static void client_identity(char *name, size_t len, int *handle)
{
    _kernel_swi_regs r;
    *handle = 0;
    name[0] = 0;
    r.r[0] = 5;
    if (_kernel_swi(Wimp_ReadSysInfo, &r, &r) == NULL && r.r[0] != 0) {
        *handle = r.r[0];
        r.r[0] = *handle;
        if (_kernel_swi(0x42680, &r, &r) == NULL && r.r[0] != 0)   /* TaskManager_TaskNameFromHandle */
            snprintf(name, len, "%s", (const char *) r.r[0]);
    }
    if (name[0] == 0)
        snprintf(name, len, "%s", program_invocation_short_name ? program_invocation_short_name : "a program");
}


#endif

/* ---- JNI's exported entry points ---- */

EXPORT jint JNICALL JNI_GetDefaultJavaVMInitArgs(void *args)
{
    JavaVMInitArgs *a = args;
    if (a->version > JNI_VERSION_21) return JNI_EVERSION;
    return 0;
}

EXPORT jint JNICALL JNI_GetCreatedJavaVMs(JavaVM **vms, jsize n, jsize *count)
{
    if (count) *count = created ? 1 : 0;
    if (created && vms && n > 0) vms[0] = &vm;
    return 0;
}

EXPORT jint JNICALL JNI_CreateJavaVM(JavaVM **pvm, void **penv, void *argp)
{
    const JavaVMInitArgs *args = argp;
    char **cp = NULL;
    int ncp = 0, i, fd;
    const char *path = NULL;

    last_error[0] = 0;
    if (created) { set_error("a Java VM is already created"); return JNI_EEXIST; }
    if (args && args->version > JNI_VERSION_21) { set_error("JNI version %#x isn't supported", (unsigned) args->version); return JNI_EVERSION; }

    fd = connect_server(args);
    if (fd < 0) {
        fprintf(stderr, "jdklink: %s\n", last_error);
        return JNI_ERR;
    }
    L.fd = fd;
    set_nonblocking(fd);
    find_link_word();
    L.broken = 0;
    L.exc = 0;

    if (args) {
        for (i = 0; i < args->nOptions; i++) {
            const char *o = args->options[i].optionString;
            if (o && strncmp(o, "-Djava.class.path=", 18) == 0) path = o + 18;
        }
    }
    if (path == NULL) path = getenv("CLASSPATH");
    while (path && *path) {
        size_t n = strcspn(path, CP_SEP);
        if (n) add_class_path_entry(path, n, &cp, &ncp);
        path += n;
        if (*path) path++;
    }

    trace("HELLO");
    begin(HELLO);
    put_u32((uint32_t) ncp);
    for (i = 0; i < ncp; i++) { put_str(cp[i]); free(cp[i]); }
    free(cp);
    {
        /* (1.2) who we are; older servers don't read it */
        char name[64];
        int handle;
        client_identity(name, sizeof name, &handle);
        put_str(name);
        put_u32((uint32_t) handle);
    }
    if (rpc() != 0) {
        end();
        set_error("Java's link server didn't take the connection");
        fprintf(stderr, "jdklink: %s\n", last_error);
        close(L.fd);
        L.fd = -1;
        return JNI_ERR;
    }
    if (get_u32() != PROTOCOL) {
        end();
        set_error("Java's link server speaks another version: update !OpenJDK and this program together");
        fprintf(stderr, "jdklink: %s\n", last_error);
        close(L.fd);
        L.fd = -1;
        return JNI_ERR;
    }
    L.jni_version = (jint) get_u32();
    end();

    trace("Java started (server protocol %u)", (unsigned) PROTOCOL);
    created = 1;
    *pvm = &vm;
    *penv = &env;
    return 0;
}
