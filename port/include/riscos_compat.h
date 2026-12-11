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

/* OpenJDK RISC OS port: constants and declarations UnixLib doesn't have.
   Force-included into every C and C++ file (-include riscos_compat.h).
   Values copied from Linux where they only need to be distinct. */
#ifndef RISCOS_COMPAT_H
#define RISCOS_COMPAT_H
#if defined(__riscos__) && !defined(__ASSEMBLER__)
#include <errno.h>
#include <signal.h>
#include <fcntl.h>
#include <unistd.h>
#include <sys/socket.h>
#include "riscos_enums.h"

/* errno values UnixLib lacks (numbers chosen above UnixLib's range). */
#ifndef ECANCELED
#define ECANCELED 200
#endif
#ifndef ENODATA
#define ENODATA 201
#endif
#ifndef EPROTO
#define EPROTO 202
#endif
#ifndef ENOLINK
#define ENOLINK 203
#endif

/* sigaction flags UnixLib lacks: accepted and ignored. */
#ifndef SA_NODEFER
#define SA_NODEFER 0x40000000
#endif
#ifndef SA_RESETHAND
#define SA_RESETHAND 0x80000000
#endif
#ifndef SA_NOCLDWAIT
#define SA_NOCLDWAIT 0x20000000
#endif

/* si_code values (Linux numbering). */
#ifndef SI_USER
#define SI_USER 0
#define SI_KERNEL 0x80
#define SI_QUEUE (-1)
#define SI_TIMER (-2)
#define SI_MESGQ (-3)
#define SI_ASYNCIO (-4)
#define SI_SIGIO (-5)
#define SI_TKILL (-6)
#endif
#ifndef ILL_ILLOPC
#define ILL_ILLOPC 1
#endif
#ifndef ILL_ILLOPN
#define ILL_ILLOPN 2
#endif
#ifndef ILL_ILLADR
#define ILL_ILLADR 3
#endif
#ifndef ILL_ILLTRP
#define ILL_ILLTRP 4
#endif
#ifndef ILL_PRVOPC
#define ILL_PRVOPC 5
#endif
#ifndef ILL_PRVREG
#define ILL_PRVREG 6
#endif
#ifndef ILL_COPROC
#define ILL_COPROC 7
#endif
#ifndef ILL_BADSTK
#define ILL_BADSTK 8
#endif
#ifndef FPE_INTDIV
#define FPE_INTDIV 1
#endif
#ifndef FPE_INTOVF
#define FPE_INTOVF 2
#endif
#ifndef FPE_FLTDIV
#define FPE_FLTDIV 3
#endif
#ifndef FPE_FLTOVF
#define FPE_FLTOVF 4
#endif
#ifndef FPE_FLTUND
#define FPE_FLTUND 5
#endif
#ifndef FPE_FLTRES
#define FPE_FLTRES 6
#endif
#ifndef FPE_FLTINV
#define FPE_FLTINV 7
#endif
#ifndef FPE_FLTSUB
#define FPE_FLTSUB 8
#endif
#ifndef SEGV_MAPERR
#define SEGV_MAPERR 1
#endif
#ifndef SEGV_ACCERR
#define SEGV_ACCERR 2
#endif
#ifndef BUS_ADRALN
#define BUS_ADRALN 1
#endif
#ifndef BUS_ADRERR
#define BUS_ADRERR 2
#endif
#ifndef BUS_OBJERR
#define BUS_OBJERR 3
#endif
#ifndef TRAP_BRKPT
#define TRAP_BRKPT 1
#endif
#ifndef TRAP_TRACE
#define TRAP_TRACE 2
#endif
#ifndef CLD_EXITED
#define CLD_EXITED 1
#endif
#ifndef CLD_KILLED
#define CLD_KILLED 2
#endif
#ifndef CLD_DUMPED
#define CLD_DUMPED 3
#endif
#ifndef CLD_TRAPPED
#define CLD_TRAPPED 4
#endif
#ifndef CLD_STOPPED
#define CLD_STOPPED 5
#endif
#ifndef CLD_CONTINUED
#define CLD_CONTINUED 6
#endif
#ifndef POLL_IN
#define POLL_IN 1
#endif
#ifndef POLL_OUT
#define POLL_OUT 2
#endif
#ifndef POLL_MSG
#define POLL_MSG 3
#endif
#ifndef POLL_ERR
#define POLL_ERR 4
#endif
#ifndef POLL_PRI
#define POLL_PRI 5
#endif
#ifndef POLL_HUP
#define POLL_HUP 6
#endif

#ifndef AF_PACKET
#define AF_PACKET 17
#endif
#ifndef IPV6_TCLASS
#define IPV6_TCLASS 67
#endif
typedef long long loff_t;
#ifndef IOV_MAX
#define IOV_MAX 1024
#endif
#ifndef _SC_IOV_MAX
#define _SC_IOV_MAX (-1001)
#endif
/* Source-specific multicast (Linux numbers; setsockopt fails at run time). */
#ifndef IP_ADD_SOURCE_MEMBERSHIP
#define IP_UNBLOCK_SOURCE 37
#define IP_BLOCK_SOURCE 38
#define IP_ADD_SOURCE_MEMBERSHIP 39
#define IP_DROP_SOURCE_MEMBERSHIP 40
#endif
#ifndef MCAST_JOIN_SOURCE_GROUP
#define MCAST_BLOCK_SOURCE 43
#define MCAST_UNBLOCK_SOURCE 44
#define MCAST_JOIN_SOURCE_GROUP 46
#define MCAST_LEAVE_SOURCE_GROUP 47
#endif
/* waitid: not in UnixLib. */
#ifndef WEXITED
#define WEXITED 4
#define WNOWAIT 0x01000000
typedef enum { P_ALL, P_PID, P_PGID } idtype_t;
#endif
#ifndef O_NOFOLLOW
#define O_NOFOLLOW 0
#endif
#ifndef _SC_GETGR_R_SIZE_MAX
#define _SC_GETGR_R_SIZE_MAX (-1002)
#endif
#ifndef _SC_GETPW_R_SIZE_MAX
#define _SC_GETPW_R_SIZE_MAX (-1000)
#endif

#include <sys/mman.h>
#include <sys/resource.h>
#include <sys/ioctl.h>
#include <sys/wait.h>
#include <limits.h>
#ifndef MAP_NORESERVE
#define MAP_NORESERVE 0
#endif
#ifndef RLIMIT_AS
/* RLIMIT_DATA (the malloc dynamic area's maximum) stands in. Not "no limit":
   with no limit, 32-bit HotSpot (os::has_allocatable_memory_limit) probes
   3800 MB with mmaps of 2 GB and more, and after that UnixLib's mmap area
   couldn't reserve even a 64 MB heap (java28, 11 Dec). A limit under 2 GB
   skips the probe. Cost: with no -Xmx the default heap is capped at half
   of it. */
#define RLIMIT_AS RLIMIT_DATA
#endif

#ifndef MAP_ANONYMOUS
#define MAP_ANONYMOUS MAP_ANON
#endif

#include <sched.h>
#include <pthread.h>
#include <time.h>
#include <string.h>

/* Functions UnixLib lacks: fail so callers take their fallback paths. */
#ifdef __cplusplus
extern "C++" {
#endif
/* CPU sets: every online processor is in the set. */
#ifndef CPU_SETSIZE
#define CPU_SETSIZE 32
typedef struct { unsigned long __bits[1]; } cpu_set_t;
#define CPU_ZERO(s) memset((s), 0, sizeof(cpu_set_t))
#define CPU_SET(c, s) ((s)->__bits[0] |= 1UL << (c))
#define CPU_ISSET(c, s) (((s)->__bits[0] >> (c)) & 1UL)
#define CPU_COUNT(s) __builtin_popcountl((s)->__bits[0])
static inline int sched_getaffinity(pid_t pid, size_t size, cpu_set_t *set)
{
  (void)pid; (void)size;
  long n = sysconf(_SC_NPROCESSORS_ONLN);
  if (n < 1) n = 1;
  if (n > 32) n = 32;
  set->__bits[0] = n == 32 ? ~0UL : (1UL << n) - 1;
  return 0;
}
#endif
#ifndef POSIX_FADV_NORMAL
#define POSIX_FADV_NORMAL 0
#define POSIX_FADV_RANDOM 1
#define POSIX_FADV_SEQUENTIAL 2
#define POSIX_FADV_WILLNEED 3
#define POSIX_FADV_DONTNEED 4
#define POSIX_FADV_NOREUSE 5
static inline int posix_fadvise(int fd, off_t off, off_t len, int advice)
{ (void)fd; (void)off; (void)len; (void)advice; return 0; }
#endif
static inline int waitid(idtype_t t, id_t id, siginfo_t *i, int o)
{ (void)t; (void)id; (void)i; (void)o; errno = ENOSYS; return -1; }
static inline int getloadavg(double *l, int n) { (void)l; (void)n; return -1; }
static inline int pthread_getcpuclockid(pthread_t t, clockid_t *c)
{ (void)t; (void)c; return ENOSYS; }
static inline int posix_fallocate(int fd, off_t off, off_t len)
{ (void)fd; (void)off; (void)len; return ENOSYS; }
static inline int mincore(void *addr, size_t len, unsigned char *vec)
{ (void)addr; (void)len; (void)vec; errno = ENOSYS; return -1; }
#ifdef __cplusplus
}
#endif

#endif /* __riscos__ */
#endif
