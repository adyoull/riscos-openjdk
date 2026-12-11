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

/* OpenJDK RISC OS port: a one-entry mount table.

   RISC OS has no mount table. Java's LinuxFileStore looks for the mount
   point of a file by walking up its path, and falls back to an entry for
   "/". So the table here holds just that: "riscos / riscos rw 0 0".
   FileStore sizes come from statvfs on the file itself (UnixLib rc59).

   The FILE * handed out is a private token, not a stdio stream: only
   getmntent/getmntent_r/endmntent may be given it. */
#ifndef RISCOS_MNTENT_H
#define RISCOS_MNTENT_H
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <errno.h>

struct mntent { char *mnt_fsname, *mnt_dir, *mnt_type, *mnt_opts; int mnt_freq, mnt_passno; };
#define MOUNTED "/etc/mtab"
#define _PATH_MOUNTED "/etc/mtab"

/* A zeroed real FILE comes first: Java hands the token to getline, rewind,
   feof and ferror too, and UnixLib's feof/ferror are macros that read the
   FILE fields. Zeroed, UnixLib's functions reject it (no stdio magic) and
   the macros read 0. */
struct __riscos_mnt_token { FILE f; int magic; int next; struct mntent e; };
#define __RISCOS_MNT_MAGIC 0x4d4e5452

static inline FILE *setmntent(const char *f, const char *m)
{
  struct __riscos_mnt_token *t = (struct __riscos_mnt_token *) calloc (1, sizeof *t);
  (void) f; (void) m;
  if (t == NULL) { errno = ENOMEM; return NULL; }
  t->magic = __RISCOS_MNT_MAGIC;
  return (FILE *) t;
}

static inline struct mntent *getmntent_r(FILE *f, struct mntent *e, char *b, int n)
{
  struct __riscos_mnt_token *t = (struct __riscos_mnt_token *) f;
  static const char fs[] = "riscos", dir[] = "/", type[] = "riscos", opts[] = "rw";
  if (t == NULL || t->magic != __RISCOS_MNT_MAGIC || t->next > 0)
    return NULL;
  if (n < (int) (sizeof fs + sizeof dir + sizeof type + sizeof opts))
    { errno = ERANGE; return NULL; }
  t->next++;
  e->mnt_fsname = strcpy (b, fs);    b += sizeof fs;
  e->mnt_dir = strcpy (b, dir);      b += sizeof dir;
  e->mnt_type = strcpy (b, type);    b += sizeof type;
  e->mnt_opts = strcpy (b, opts);
  e->mnt_freq = 0;
  e->mnt_passno = 0;
  return e;
}

static inline struct mntent *getmntent(FILE *f)
{
  static char buf[64];
  struct __riscos_mnt_token *t = (struct __riscos_mnt_token *) f;
  if (t == NULL || t->magic != __RISCOS_MNT_MAGIC)
    return NULL;
  return getmntent_r (f, &t->e, buf, (int) sizeof buf);
}

static inline int endmntent(FILE *f)
{
  struct __riscos_mnt_token *t = (struct __riscos_mnt_token *) f;
  if (t != NULL && t->magic == __RISCOS_MNT_MAGIC)
    { t->magic = 0; free (t); }
  return 1;
}

static inline char *hasmntopt(const struct mntent *e, const char *o)
{
  return (e != NULL && e->mnt_opts != NULL) ? strstr (e->mnt_opts, o) : NULL;
}
#endif
