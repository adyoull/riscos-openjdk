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

/* riscos_fcglue.c: fontconfig for the static RISC OS JDK.
 *
 * libfontconfig.a and libexpat.a come from the riscos-gtk SDK (fontconfig
 * 2.14.1 with its RISC OS patches) and are linked in by ro-link.sh, which
 * also lists their symbols for dlsym: the JDK's fontpath.c looks every Fc
 * function up by name.
 *
 * riscos_fontconfig_setup() is called once, before the JDK's first
 * fontconfig query, and makes the config Java uses, as riscos-gtk's
 * gdkfontconfig-riscos.c does for GTK programs:
 * - With PackMan's FontConfig (UnixFC$Dir, fonts/fonts.conf): the system's
 *   set-up, its fonts (UnixFont:) and its shared cache.
 * - Without it: an empty config (no "can't load the default config" error).
 * - The desktop's fonts, as the riscos-gtk converter wrote them (OpenType
 *   copies in <Choices$Write>.GTK.FontCache), added one file at a time
 *   (FileCore doesn't change a folder's date when files are added, so a
 *   cached folder scan could miss new ones).
 * - Homerton, Trinity and Corpus first for sans-serif, serif and
 *   monospace, so Java's logical fonts (Dialog, SansSerif, Serif,
 *   Monospaced) look like the desktop.
 * RISCOS_JAVA_FONTS=0 leaves out the desktop fonts and the preferences;
 * RISCOS_JAVA_DEBUG prints what was set up.
 */
#include <stdlib.h>
#include <string.h>
#include <stdio.h>
#include <sys/time.h>
#include <fontconfig/fontconfig.h>
#include <unixlib/local.h>
#include <dirent.h>
#include <unistd.h>
#include <sys/stat.h>

/* FreeType's BDF module isn't in the JDK's FreeType; fontconfig asks it
   only for BDF/PCF bitmap fonts, which RISC OS doesn't have. */
typedef struct BDF_PropertyRec_ *BDF_Property;
int FT_Get_BDF_Property(void *face, const char *prop_name, BDF_Property aproperty)
{
  (void)face; (void)prop_name; (void)aproperty;
  return 6;   /* FT_Err_Invalid_Argument */
}

static const char prefer_rules[] =
  "<?xml version=\"1.0\"?>\n<!DOCTYPE fontconfig SYSTEM \"fonts.dtd\">\n<fontconfig>\n"
  " <alias><family>sans-serif</family><prefer><family>Homerton</family></prefer></alias>\n"
  " <alias><family>serif</family><prefer><family>Trinity</family></prefer></alias>\n"
  " <alias><family>monospace</family><prefer><family>Corpus</family></prefer></alias>\n"
  "</fontconfig>\n";

/* A RISC OS variable holding a RISC OS path, as a Unix path in OUT. */
static int unix_path_of(const char *var, const char *leaf, char *out, size_t len)
{
  char ro[1024];
  const char *v = getenv(var);       /* UnixLib reuses this buffer: copy now */
  if (v == NULL || *v == '\0')
    return 0;
  snprintf(ro, sizeof ro, "%s%s", v, leaf);
  return __unixify_std(ro, out, len, __RISCOSIFY_FILETYPE_NOTFOUND) != NULL;
}

/* The desktop's fonts: the .otf files the riscos-gtk converter writes. */
static int is_otf(const char *name)
{
  size_t l = strlen(name);
  return l >= 5 && strcmp(name + l - 4, ".otf") == 0;
}

/* What the font directory holds: how many fonts, their newest date and
   their total size. fontconfig checks its cache against the directory's
   own date, which RISC OS filing systems don't reliably change when a file
   is added, so this decides whether the cache is still right. */
static int font_stamp(const char *dir, char *out, size_t len)
{
  DIR *d = opendir(dir);
  struct dirent *e;
  struct stat st;
  char path[1280];
  long n = 0;
  unsigned long long size = 0;
  long long newest = 0;
  if (d == NULL)
    return 0;
  while ((e = readdir(d)) != NULL)
    {
      if (!is_otf(e->d_name))
        continue;
      snprintf(path, sizeof path, "%s/%s", dir, e->d_name);
      if (stat(path, &st) != 0)
        continue;
      n++;
      size += (unsigned long long)st.st_size;
      if ((long long)st.st_mtime > newest)
        newest = (long long)st.st_mtime;
    }
  closedir(d);
  snprintf(out, len, "fonts %ld newest %lld bytes %llu\n", n, newest, size);
  return 1;
}

/* Put DIR's fonts in CONFIG as application fonts. With CACHE (a Unix
   directory, <Choices$Write>.OpenJDK.FontCache), fontconfig reads them
   from its cache there instead of opening every file, and writes the cache
   when there is none; the stamp beside it says when to make it again. */
static int add_desktop_fonts(FcConfig *config, const char *dir, const char *cache, int *cached)
{
  char stamp[128], old[128] = "", stampfile[1100];
  FcFontSet *app;
  FILE *f;
  int fresh = 0;

  *cached = 0;
  if (cache != NULL && font_stamp(dir, stamp, sizeof stamp))
    {
      snprintf(stampfile, sizeof stampfile, "%s/stamp", cache);
      if ((f = fopen(stampfile, "r")) != NULL)
        {
          if (fgets(old, sizeof old, f) == NULL)
            old[0] = '\0';
          fclose(f);
        }
      fresh = strcmp(old, stamp) == 0;
      if (!fresh)
        FcDirCacheUnlink((const FcChar8 *)dir, config);  /* fonts changed */
    }
  if (!FcConfigAppFontAddDir(config, (const FcChar8 *)dir))
    return 0;
  if (cache != NULL && !fresh && (f = fopen(stampfile, "w")) != NULL)
    {
      fputs(stamp, f);
      fclose(f);
    }
  *cached = fresh;
  app = FcConfigGetFonts(config, FcSetApplication);
  return app ? app->nfont : 0;
}

/* fontconfig's cache directory, set from XML (its only way), escaped. */
static int set_cache_dir(FcConfig *config, const char *cache)
{
  char xml[2600], *o = xml;
  const char *head = "<?xml version=\"1.0\"?>\n<fontconfig><cachedir>";
  const char *tail = "</cachedir></fontconfig>\n";
  o += snprintf(o, sizeof xml, "%s", head);
  for (const char *c = cache; *c && o < xml + sizeof xml - 64; c++)
    {
      if (*c == '&') o += sprintf(o, "&amp;");
      else if (*c == '<') o += sprintf(o, "&lt;");
      else if (*c == '>') o += sprintf(o, "&gt;");
      else *o++ = *c;
    }
  snprintf(o, xml + sizeof xml - o, "%s", tail);
  return FcConfigParseAndLoadFromMemory(config, (const FcChar8 *)xml, FcFalse);
}

static int fontconfig_setup(void *unused);

/* MWC: the set-up reads every font file, and on a worker core each file
   call waits for core 0 (38 s instead of 11 s for 114 fonts on a Pi 4).
   So it runs on the launcher's core-0 thread when there is one (libjli's
   riscos_run_on_core0, which calls it directly without MWC). */
void riscos_fontconfig_setup(void)
{
  extern int riscos_run_on_core0(int (*)(void *), void *) __attribute__((weak));
  static int done;
  struct timeval t0, t1;

  if (done)
    return;
  done = 1;
  gettimeofday(&t0, NULL);
  if (riscos_run_on_core0 != NULL)
    riscos_run_on_core0(fontconfig_setup, NULL);
  else
    fontconfig_setup(NULL);
  gettimeofday(&t1, NULL);
  if (getenv("RISCOS_JAVA_DEBUG") != NULL)
    fprintf(stderr, "java: fonts: set-up took %ld ms%s\n",
            (long)((t1.tv_sec - t0.tv_sec) * 1000 + (t1.tv_usec - t0.tv_usec) / 1000),
            riscos_run_on_core0 != NULL ? " (through the core-0 thread)" : "");
}

static int fontconfig_setup(void *unused)
{
  char fcdir[1024], conf[1100], path[1100], cache[1024];
  const char *off = getenv("RISCOS_JAVA_FONTS");
  int desktop = !(off != NULL && strcmp(off, "0") == 0);
  int debug = getenv("RISCOS_JAVA_DEBUG") != NULL;
  const char *setup = "an empty set-up (PackMan's FontConfig isn't installed)";
  FcConfig *config = NULL;
  FcFontSet *sys, *app;
  int n = 0, cached = 0;

  (void)unused;
  cache[0] = '\0';
  /* another program's settings mustn't redirect ours */
  unsetenv("FONTCONFIG_SYSROOT");
  if (unix_path_of("UnixFC$Dir", "", fcdir, sizeof fcdir))
    {
      snprintf(conf, sizeof conf, "%s/fonts/fonts.conf", fcdir);
      snprintf(path, sizeof path, "%s/fonts", fcdir);
      if (access(conf, R_OK) == 0)
        {
          setenv("FONTCONFIG_FILE", conf, 1);
          setenv("FONTCONFIG_PATH", path, 1);
          config = FcInitLoadConfigAndFonts();
          setup = config ? "the system's (UnixFC)" : "an empty set-up (UnixFC's didn't load)";
        }
    }
  if (config == NULL)
    config = FcConfigCreate();
  if (config == NULL)
    {
      fprintf(stderr, "java: fonts: fontconfig couldn't make a set-up\n");
      return -1;
    }
  if (desktop)
    {
      char mine[1024];
      const char *fc = NULL;
      /* fontconfig's cache of them: Choices:OpenJDK.FontCache */
      if (unix_path_of("Choices$Write", ".OpenJDK", mine, sizeof mine))
        {
          mkdir(mine, 0777);
          strncat(mine, "/FontCache", sizeof mine - strlen(mine) - 1);
          mkdir(mine, 0777);
          if (set_cache_dir(config, mine))
            fc = mine;
        }
      if (unix_path_of("Choices$Write", ".GTK.FontCache", cache, sizeof cache))
        n = add_desktop_fonts(config, cache, fc, &cached);
      if (!FcConfigParseAndLoadFromMemory(config, (const FcChar8 *)prefer_rules, FcFalse))
        fprintf(stderr, "java: fonts: the desktop font preferences didn't load\n");
    }
  FcConfigSetCurrent(config);
  if (debug)
    {
      sys = FcConfigGetFonts(config, FcSetSystem);
      app = FcConfigGetFonts(config, FcSetApplication);
      fprintf(stderr, "java: fonts: %s; %d system fonts, %d application fonts (%d desktop fonts from %s, %s)\n",
              setup, sys ? sys->nfont : 0, app ? app->nfont : 0, n, desktop ? cache : "-",
              cached ? "fontconfig's cache" : "read from the files");
    }
  FcConfigDestroy(config);           /* FcConfigSetCurrent holds it */
  return 0;
}
