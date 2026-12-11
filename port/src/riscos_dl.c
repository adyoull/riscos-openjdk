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

/* OpenJDK RISC OS port: dlopen/dlsym for a statically linked java.
 *
 * The static JDK finds its own functions by name: the launcher looks up
 * JNI_CreateJavaVM, HotSpot looks up every native method (Java_...) and
 * each library's JNI_OnLoad_<name>. A static RISC OS program has no symbol
 * table at run time, so the link adds one (riscos_symtab.c, generated from
 * the JDK's static libraries by gen-symtab.py) and these functions search it.
 * They replace the toolchain's libdl stubs (which always fail).
 */
#include <dlfcn.h>
#include <string.h>
#include <stddef.h>

struct riscos_sym { const char *name; void *addr; };
extern const struct riscos_sym __riscos_symtab[];   /* sorted by name */
extern const unsigned __riscos_symtab_n;

static const char *last_error;
static int self_handle;     /* its address is the handle for "this program" */

void *dlopen(const char *file, int mode)
{
  (void)mode;
  if (file == NULL)
    return &self_handle;
  /* Every JDK library is built in; there is nothing else to load. */
  last_error = "dlopen: RISC OS programs are linked statically; only the program itself can be opened";
  return NULL;
}

static void *lookup(const char *name)
{
  unsigned lo = 0, hi = __riscos_symtab_n;
  while (lo < hi)
    {
      unsigned mid = (lo + hi) / 2;
      int c = strcmp(name, __riscos_symtab[mid].name);
      if (c == 0)
        return __riscos_symtab[mid].addr;
      if (c < 0)
        hi = mid;
      else
        lo = mid + 1;
    }
  return NULL;
}

void *dlsym(void *handle, const char *name)
{
  void *p;
  if (handle != &self_handle && handle != RTLD_DEFAULT && handle != RTLD_NEXT)
    {
      last_error = "dlsym: not a handle from dlopen";
      return NULL;
    }
  p = name ? lookup(name) : NULL;
  if (p == NULL)
    last_error = "dlsym: symbol not found";
  return p;
}

int dlclose(void *handle)
{
  (void)handle;
  return 0;
}

const char *dlerror(void)
{
  const char *e = last_error;
  last_error = NULL;
  return e;
}

/* The program's code, from the linker script. One static image holds
   everything, libjvm included. */
extern char __executable_start[], _etext[];

int dladdr(void *addr, Dl_info *info)
{
  /* Only code addresses: heap, stacks and the code cache aren't ours to
     name, and the table's data symbols (all above _etext) mustn't be the
     answer for a pc. Nearest symbol at or below addr. */
  const struct riscos_sym *best = NULL;
  unsigned i;
  if ((char *)addr < __executable_start || (char *)addr >= _etext)
    return 0;
  for (i = 0; i < __riscos_symtab_n; i++)
    {
      const struct riscos_sym *s = &__riscos_symtab[i];
      if ((char *)s->addr <= (char *)addr && (best == NULL || (char *)s->addr > (char *)best->addr))
        best = s;
    }
  memset(info, 0, sizeof *info);
  info->dli_fname = "java";
  info->dli_fbase = __executable_start;
  if (best != NULL)
    {
      info->dli_sname = best->name;
      info->dli_saddr = best->addr;
    }
  return 1;
}
