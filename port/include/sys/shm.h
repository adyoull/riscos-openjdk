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

/* OpenJDK RISC OS port: no System V shared memory; calls fail (ENOSYS). */
#ifndef RISCOS_SYS_SHM_H
#define RISCOS_SYS_SHM_H
#include <sys/ipc.h>
#include <errno.h>
#include <stddef.h>
#define SHM_HUGETLB 04000
#define SHM_RND 020000
#define SHM_REMAP 040000
struct shmid_ds { int shm_perm; size_t shm_segsz; };
static inline int shmget(key_t k, size_t s, int f) { (void)k; (void)s; (void)f; errno = ENOSYS; return -1; }
static inline void *shmat(int id, const void *a, int f) { (void)id; (void)a; (void)f; errno = ENOSYS; return (void *)-1; }
static inline int shmdt(const void *a) { (void)a; errno = ENOSYS; return -1; }
static inline int shmctl(int id, int c, struct shmid_ds *b) { (void)id; (void)c; (void)b; errno = ENOSYS; return -1; }
#endif
