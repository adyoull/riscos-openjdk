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

/* OpenJDK RISC OS port: there are no Linux system calls. The numbers are
   Linux's (ARM EABI) so code compiles; syscall() answers gettid and fails
   everything else with ENOSYS, so callers take their fallback paths. */
#ifndef RISCOS_SYS_SYSCALL_H
#define RISCOS_SYS_SYSCALL_H
#include <errno.h>
#include <stdint.h>
#include <pthread.h>
#define SYS_gettid 224
#define SYS_futex 240
#define SYS_futex_time64 422
#define SYS_get_mempolicy 320
#define SYS_getcpu 345
#define SYS_membarrier 389
#define SYS_memfd_create 385
#define SYS_fallocate 352
#define __NR_gettid SYS_gettid
#ifdef __cplusplus
extern "C++" {
#endif
static inline long syscall(long n, ...) {
  if (n == SYS_gettid) return (long)(intptr_t)pthread_self();
  errno = ENOSYS;
  return -1;
}
#ifdef __cplusplus
}
#endif
#endif
