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

/* OpenJDK RISC OS port: functions UnixLib doesn't provide, linked into every
   program and library (riscos_compat.o is on the link line, maybe twice: so every definition is weak). */
#include <errno.h>
#include <string.h>
#include <stdio.h>
#include <stdlib.h>
#include <stdint.h>

/* -fstack-protector support (UnixLib has no libssp). */
__attribute__((weak)) uintptr_t __stack_chk_guard = 0x5aa5c33cu;
__attribute__((weak)) void __stack_chk_fail(void)
{
  fputs("OpenJDK: stack smashing detected\n", stderr);
  abort();
}

/* BSD flock: RISC OS has no file locks between programs; always succeeds.
   (Failing instead would make every JVM warn and drop its perfdata file;
   the cost of succeeding is that two JVMs at once could each take the
   other's hsperfdata file for stale, which only affects jstat-style tools.) */
__attribute__((weak)) int flock(int fd, int op)
{
  (void)fd; (void)op;
  return 0;
}

/* The XSI strerror_r (glibc's __xpg_strerror_r). */
__attribute__((weak)) int __xpg_strerror_r(int errnum, char *buf, size_t len)
{
  int saved = errno;             /* strerror sets EINVAL for unknown numbers */
  const char *s = strerror(errnum);
  errno = saved;
  if (len == 0)
    return ERANGE;
  strncpy(buf, s ? s : "Unknown error", len - 1);
  buf[len - 1] = '\0';
  return 0;
}

