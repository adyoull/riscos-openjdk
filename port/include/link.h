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

/* OpenJDK RISC OS port: a static program has no loaded-object list.
   dl_iterate_phdr reports nothing; dlinfo fails. */
#ifndef RISCOS_LINK_H
#define RISCOS_LINK_H
#include <elf.h>
#include <stddef.h>
#include <errno.h>
#define ElfW(type) Elf32_##type
#ifndef EM_486
#define EM_486 6
#endif
struct link_map { Elf32_Addr l_addr; char *l_name; void *l_ld; struct link_map *l_next, *l_prev; };
struct dl_phdr_info { Elf32_Addr dlpi_addr; const char *dlpi_name; const Elf32_Phdr *dlpi_phdr; Elf32_Half dlpi_phnum; };
#define RTLD_DI_LINKMAP 2
static inline int dl_iterate_phdr(int (*cb)(struct dl_phdr_info *, size_t, void *), void *data)
{ (void)cb; (void)data; return 0; }
static inline int dlinfo(void *handle, int request, void *info)
{ (void)handle; (void)request; (void)info; errno = ENOSYS; return -1; }
#endif
