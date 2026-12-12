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

package riscos.wimp;

/**
 * The RISC OS Wimp, for OpenJDK's RISC OS port (M5 stage 1): a task, windows
 * whose pixels Java supplies, and the poll loop. Natives in libriscoswimp.
 * Coordinates are pixels from the top left of the screen or window.
 */
public final class Wimp {
    public static final int NULL_REASON = 0, REDRAW = 1, OPEN = 2, CLOSE = 3,
        POINTER_LEAVING = 4, POINTER_ENTERING = 5, MOUSE_CLICK = 6, KEY = 8,
        MESSAGE = 17, MESSAGE_RECORDED = 18;

    static {
        System.load(System.getProperty("java.home") + "/lib/libriscoswimp.so");
    }

    private Wimp() {}

    /** Wimp_Initialise; the task handle, 0 if it failed. */
    public static native int init(String taskName);
    /** Width, height (pixels), x and y eigen factors. */
    public static native int[] screen();
    /** A window with a title bar, back and close icons, opened at the front. */
    public static native int createWindow(String title, int x, int y, int w, int h);
    /** Show a rectangle of TYPE_INT_RGB pixels (stride ints a row) in a window. */
    public static native void update(int handle, int[] pixels, int stride, int x, int y, int w, int h);
    /** One Wimp_PollIdle (at most cs centiseconds); the reason, the Wimp's 64-word block in block. */
    public static native int poll(int[] block, int cs);
    /** x, y (screen pixels), buttons, window, icon. */
    public static native int[] pointer();
    /** The window's work area on screen: x, y, w, h. */
    public static native int[] windowState(int handle);
    public static native void deleteWindow(int handle);
    public static native void closeDown();
}
