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

/*
 * riscos_wimp.c: OpenJDK's RISC OS Wimp layer (M5 stage 1), the natives of
 * riscos.wimp.Wimp. The design follows riscos-gtk's Wimp server
 * (gdk/riscos/gdkriscos-server.c):
 *   - each window's pixels are a 32 bpp sprite in the screen's colour
 *     order (TBGR on the usual desktop: OS_SpriteOp doesn't convert TRGB
 *     to TBGR); Java's TYPE_INT_RGB pixels (&00RRGGBB) are copied in with
 *     red and blue swapped;
 *   - redraw and open-window requests are handled here, in poll, from the
 *     sprite, without Java;
 *   - the task's VFP context is made active again straight after
 *     Wimp_PollIdle (riscos-gtk's gdkvfp-riscos.h).
 * Coordinates given to and from Java are pixels from the screen's (or the
 * window's) top left; the Wimp's are OS units from the bottom left. A
 * window's work area is (0, -h, w, 0) in OS units with no scrolling.
 * SWIs as in the PRMs.
 */
#include <jni.h>
#include <kernel.h>
#include <stdlib.h>
#include <string.h>
#include <stdio.h>

#define Wimp_Initialise     0x400C0
#define Wimp_CreateWindow   0x400C1
#define Wimp_DeleteWindow   0x400C3
#define Wimp_OpenWindow     0x400C5
#define Wimp_CloseWindow    0x400C6
#define Wimp_RedrawWindow   0x400C8
#define Wimp_UpdateWindow   0x400C9
#define Wimp_GetRectangle   0x400CA
#define Wimp_GetWindowState 0x400CB
#define Wimp_GetPointerInfo 0x400CF
#define Wimp_CloseDown      0x400DD
#define Wimp_PollIdle       0x400E1
#define OS_SpriteOp         0x2E
#define OS_ReadModeVariable 0x35
#define VFPSupport_ChangeContext 0x58EC3
#define VFPSupport_ActiveContext 0x58EC6

#define WF_MOVEABLE   (1u << 1)
#define WF_BACK       (1u << 24)
#define WF_CLOSE      (1u << 25)
#define WF_TITLE      (1u << 26)
#define WF_NEW_FORMAT (1u << 31)

#define MAX_WINDOWS 32
#define TITLE_MAX 256

typedef struct {
  int handle;                 /* Wimp window handle, 0 = free slot */
  int w, h;                   /* pixels */
  int *area;                  /* sprite area with one 32 bpp sprite */
  unsigned *pixels;           /* its pixels, w a row, TBGR */
  char title[TITLE_MAX];
} Win;

static Win wins[MAX_WINDOWS];
static int task;              /* our task handle, 0 before init */
static int xeig = 1, yeig = 1, scr_w, scr_h;

static _kernel_oserror *swi(int n, _kernel_swi_regs *r)
{
  return _kernel_swi(n, r, r);
}

static int mode_var(int v)
{
  _kernel_swi_regs r;
  r.r[0] = -1;
  r.r[1] = v;
  swi(OS_ReadModeVariable, &r);
  return r.r[2];
}

static Win *find(int handle)
{
  for (int i = 0; i < MAX_WINDOWS; i++)
    if (wins[i].handle == handle && handle != 0)
      return &wins[i];
  return NULL;
}

/* VFP after Wimp_PollIdle (riscos-gtk gdkvfp-riscos.h): our context active
   again, and activated now, in ARM code. */
static int vfp_mine(void)
{
  _kernel_swi_regs r;
  if (_kernel_swi(VFPSupport_ActiveContext, &r, &r) != NULL)
    return 0;
  return r.r[0];
}

static __attribute__((target("arm"), noinline)) void vfp_touch(void)
{
  unsigned fpscr;
  __asm__ volatile ("vmrs %0, fpscr" : "=r"(fpscr));
  (void)fpscr;
}

static void vfp_reclaim(int context)
{
  _kernel_swi_regs r;
  if (context == 0)
    return;
  if (_kernel_swi(VFPSupport_ActiveContext, &r, &r) == NULL && r.r[0] != context)
    {
      r.r[0] = context;
      r.r[1] = 0;
      _kernel_swi(VFPSupport_ChangeContext, &r, &r);
    }
  vfp_touch();
}

static void closedown(void)
{
  _kernel_swi_regs r;
  if (task == 0)
    return;
  r.r[0] = task;
  r.r[1] = 0x4B534154;        /* "TASK" */
  swi(Wimp_CloseDown, &r);
  task = 0;
}

/* Plot win's sprite for one Wimp rectangle loop (redraw or update). block
   is the RedrawWindow block: visible area at +4, scroll at +20. */
static void plot_loop(Win *win, int *block, int more)
{
  _kernel_swi_regs r;
  while (more)
    {
      int ox = block[1] - block[5];               /* work area origin, screen OS units */
      int oy = block[4] - block[6];
      r.r[0] = 512 + 34;                          /* PutSpriteUserCoords */
      r.r[1] = (int)win->area;
      r.r[2] = (int)((char *)win->area + win->area[2]);
      r.r[3] = ox;
      r.r[4] = oy - (win->h << yeig);
      r.r[5] = 0;                                 /* overwrite */
      swi(OS_SpriteOp, &r);
      r.r[1] = (int)block;
      if (swi(Wimp_GetRectangle, &r) != NULL)
        break;
      more = r.r[0];
    }
}

/* int init(String taskName): Wimp_Initialise; the task handle, or 0 */
JNIEXPORT jint JNICALL Java_riscos_wimp_Wimp_init(JNIEnv *env, jclass cls, jstring name)
{
  static char tname[64];
  static int messages[] = { 0 };      /* only Message_Quit */
  _kernel_swi_regs r;
  const char *s = (*env)->GetStringUTFChars(env, name, NULL);
  if (task != 0)
    return task;
  snprintf(tname, sizeof tname, "%s", s ? s : "OpenJDK");
  if (s)
    (*env)->ReleaseStringUTFChars(env, name, s);
  r.r[0] = 380;
  r.r[1] = 0x4B534154;
  r.r[2] = (int)tname;
  r.r[3] = (int)messages;
  if (swi(Wimp_Initialise, &r) != NULL)
    return 0;
  task = r.r[1];
  xeig = mode_var(4);
  yeig = mode_var(5);
  scr_w = mode_var(11) + 1;
  scr_h = mode_var(12) + 1;
  atexit(closedown);
  return task;
}

/* int[] screen(): width, height (pixels), xeig, yeig */
JNIEXPORT jintArray JNICALL Java_riscos_wimp_Wimp_screen(JNIEnv *env, jclass cls)
{
  jint v[4] = { scr_w, scr_h, xeig, yeig };
  jintArray a = (*env)->NewIntArray(env, 4);
  if (a)
    (*env)->SetIntArrayRegion(env, a, 0, 4, v);
  return a;
}

/* int createWindow(String title, int x, int y, int w, int h): a window
   with a title bar, back and close, opened at the front with its top left
   at (x, y) screen pixels; its handle, or 0 */
JNIEXPORT jint JNICALL Java_riscos_wimp_Wimp_createWindow(JNIEnv *env, jclass cls, jstring title,
                                                          jint x, jint y, jint w, jint h)
{
  int block[22];
  unsigned char *colours = (unsigned char *)&block[8];
  _kernel_swi_regs r;
  Win *win = NULL;
  int bytes, *spr;
  const char *t;

  if (task == 0 || w <= 0 || h <= 0)
    return 0;
  for (int i = 0; i < MAX_WINDOWS && win == NULL; i++)
    if (wins[i].handle == 0)
      win = &wins[i];
  if (win == NULL)
    return 0;
  /* the sprite: area header 16 bytes, sprite header 44, w x h words */
  bytes = 16 + 44 + w * h * 4;
  win->area = calloc(1, bytes);
  if (win->area == NULL)
    return 0;
  win->area[0] = bytes;
  win->area[1] = 1;
  win->area[2] = 16;
  win->area[3] = bytes;
  spr = win->area + 4;
  spr[0] = 44 + w * h * 4;
  memcpy(&spr[1], "java\0\0\0\0\0\0\0\0", 12);
  spr[4] = w - 1;                       /* width in words - 1 */
  spr[5] = h - 1;
  spr[6] = 0;
  spr[7] = 31;
  spr[8] = 44;
  spr[9] = 44;                          /* no mask */
  spr[10] = (6 << 27) | ((180 >> yeig) << 14) | ((180 >> xeig) << 1) | 1;  /* 32 bpp TBGR */
  win->pixels = (unsigned *)(spr + 11);
  for (int i = 0; i < w * h; i++)
    win->pixels[i] = 0x00FFFFFF;
  win->w = w;
  win->h = h;
  t = (*env)->GetStringUTFChars(env, title, NULL);
  snprintf(win->title, sizeof win->title, "%s", t ? t : "");
  if (t)
    (*env)->ReleaseStringUTFChars(env, title, t);

  memset(block, 0, sizeof block);
  block[0] = x << xeig;
  block[3] = (scr_h - y) << yeig;
  block[2] = block[0] + (w << xeig);
  block[1] = block[3] - (h << yeig);
  block[6] = -1;
  block[7] = WF_NEW_FORMAT | WF_MOVEABLE | WF_TITLE | WF_BACK | WF_CLOSE;
  colours[0] = 7; colours[1] = 2; colours[2] = 7;
  colours[3] = 255;                     /* work area: we plot all of it */
  colours[4] = 3; colours[5] = 1; colours[6] = 12; colours[7] = 0;
  block[10] = 0;
  block[11] = -(h << yeig);
  block[12] = w << xeig;
  block[13] = 0;
  block[14] = 0x119;                    /* title: text, centred, indirected */
  block[15] = 10 << 12;                 /* buttons: double/click/drag */
  block[16] = 1;
  block[17] = (32 << 16) | 32;
  block[18] = (int)win->title;
  block[19] = -1;
  block[20] = TITLE_MAX;
  block[21] = 0;
  r.r[1] = (int)block;
  if (swi(Wimp_CreateWindow, &r) != NULL)
    {
      free(win->area);
      win->area = NULL;
      return 0;
    }
  win->handle = r.r[0];
  /* open it at the front: Wimp_OpenWindow takes handle, visible, scroll, behind */
  {
    int open[8];
    open[0] = win->handle;
    memcpy(&open[1], &block[0], 4 * 4);
    open[5] = 0;
    open[6] = 0;
    open[7] = -1;
    r.r[1] = (int)open;
    swi(Wimp_OpenWindow, &r);
  }
  return win->handle;
}

/* void update(int handle, int[] pixels, int stride, int x, int y, int w,
   int h): pixels (Java's &00RRGGBB, stride ints a row, the rectangle at
   (x, y) of the window) into the window's sprite, and shown */
JNIEXPORT void JNICALL Java_riscos_wimp_Wimp_update(JNIEnv *env, jclass cls, jint handle,
                                                    jintArray pixels, jint stride,
                                                    jint x, jint y, jint w, jint h)
{
  Win *win = find(handle);
  int block[11];
  _kernel_swi_regs r;
  jint *src;

  if (win == NULL)
    return;
  if (x < 0) { w += x; x = 0; }
  if (y < 0) { h += y; y = 0; }
  if (x + w > win->w) w = win->w - x;
  if (y + h > win->h) h = win->h - y;
  if (w <= 0 || h <= 0)
    return;
  src = (*env)->GetPrimitiveArrayCritical(env, pixels, NULL);
  if (src == NULL)
    return;
  for (int j = 0; j < h; j++)
    {
      const unsigned *s = (const unsigned *)src + (size_t)(y + j) * stride + x;
      unsigned *d = win->pixels + (size_t)(y + j) * win->w + x;
      for (int i = 0; i < w; i++)
        {
          unsigned p = s[i];
          d[i] = (p & 0xFF00) | ((p >> 16) & 0xFF) | ((p & 0xFF) << 16);
        }
    }
  (*env)->ReleasePrimitiveArrayCritical(env, pixels, src, JNI_ABORT);
  block[0] = handle;
  block[1] = x << xeig;
  block[2] = -((y + h) << yeig);
  block[3] = (x + w) << xeig;
  block[4] = -(y << yeig);
  r.r[1] = (int)block;
  if (swi(Wimp_UpdateWindow, &r) == NULL)
    plot_loop(win, block, r.r[0]);
}

/* int poll(int[] block, int cs): one Wimp_PollIdle, returning by monotonic
   time + cs at the latest; the reason code, and the Wimp's block (64 words)
   in block. Redraw and open-window requests are dealt with here. */
JNIEXPORT jint JNICALL Java_riscos_wimp_Wimp_poll(JNIEnv *env, jclass cls, jintArray jblock, jint cs)
{
  int block[64];
  _kernel_swi_regs r;
  int vfp, reason;

  if (task == 0)
    return -1;
  r.r[0] = 0x0000;                       /* all events, with null events */
  r.r[1] = (int)block;
  {
    _kernel_swi_regs t;
    _kernel_swi(0x42, &t, &t);           /* OS_ReadMonotonicTime */
    r.r[2] = t.r[0] + cs;
  }
  r.r[3] = 0;
  vfp = vfp_mine();
  if (swi(Wimp_PollIdle, &r) != NULL)
    {
      vfp_reclaim(vfp);
      return -1;
    }
  vfp_reclaim(vfp);
  reason = r.r[0];
  if (reason == 1)                       /* Redraw_Window_Request */
    {
      Win *win = find(block[0]);
      r.r[1] = (int)block;
      if (swi(Wimp_RedrawWindow, &r) == NULL)
        {
          if (win != NULL)
            plot_loop(win, block, r.r[0]);
          else
            while (r.r[0] && swi(Wimp_GetRectangle, &r) == NULL)
              ;
        }
    }
  else if (reason == 2)                  /* Open_Window_Request */
    {
      r.r[1] = (int)block;
      swi(Wimp_OpenWindow, &r);
    }
  if (jblock != NULL)
    (*env)->SetIntArrayRegion(env, jblock, 0, 64, (jint *)block);
  return reason;
}

/* int[] pointer(): x, y (screen pixels from the top left), buttons, window
   handle (-1 the background), icon */
JNIEXPORT jintArray JNICALL Java_riscos_wimp_Wimp_pointer(JNIEnv *env, jclass cls)
{
  int b[5];
  _kernel_swi_regs r;
  jint v[5] = { 0, 0, 0, -1, -1 };
  jintArray a;
  r.r[1] = (int)b;
  if (swi(Wimp_GetPointerInfo, &r) == NULL)
    {
      v[0] = b[0] >> xeig;
      v[1] = scr_h - 1 - (b[1] >> yeig);
      v[2] = b[2];
      v[3] = b[3];
      v[4] = b[4];
    }
  a = (*env)->NewIntArray(env, 5);
  if (a)
    (*env)->SetIntArrayRegion(env, a, 0, 5, v);
  return a;
}

/* int[] windowState(int handle): visible area x, y, w, h in screen pixels
   from the top left (the work area's top left is x, y) */
JNIEXPORT jintArray JNICALL Java_riscos_wimp_Wimp_windowState(JNIEnv *env, jclass cls, jint handle)
{
  int b[9];
  _kernel_swi_regs r;
  jint v[4] = { 0, 0, 0, 0 };
  jintArray a;
  b[0] = handle;
  r.r[1] = (int)b;
  if (swi(Wimp_GetWindowState, &r) == NULL)
    {
      v[0] = b[1] >> xeig;
      v[1] = scr_h - (b[4] >> yeig);
      v[2] = (b[3] - b[1]) >> xeig;
      v[3] = (b[4] - b[2]) >> yeig;
    }
  a = (*env)->NewIntArray(env, 4);
  if (a)
    (*env)->SetIntArrayRegion(env, a, 0, 4, v);
  return a;
}

/* void deleteWindow(int handle) */
JNIEXPORT void JNICALL Java_riscos_wimp_Wimp_deleteWindow(JNIEnv *env, jclass cls, jint handle)
{
  Win *win = find(handle);
  _kernel_swi_regs r;
  int b[1] = { handle };
  if (win == NULL)
    return;
  r.r[1] = (int)b;
  swi(Wimp_DeleteWindow, &r);
  free(win->area);
  memset(win, 0, sizeof *win);
}

/* void closeDown() */
JNIEXPORT void JNICALL Java_riscos_wimp_Wimp_closeDown(JNIEnv *env, jclass cls)
{
  closedown();
}
