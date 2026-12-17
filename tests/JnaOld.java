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

import com.sun.jna.*;

// JNA across versions: run with any jna.jar from 5.0 on. Uses only API
// present in 5.0 (Native.loadLibrary, which later versions still have).
public class JnaOld {
    public interface CLib extends Library {
        CLib INSTANCE = (CLib) Native.loadLibrary("c", CLib.class);
        int abs(int x);
        int getpid();
        NativeLong strlen(String s);
        String getenv(String name);
        int snprintf(byte[] buf, int n, String fmt, Object... args);
        interface Cmp extends Callback { int invoke(Pointer a, Pointer b); }
        void qsort(Pointer base, int n, int size, Cmp cmp);
    }

    public static void main(String[] a) {
        CLib c = CLib.INSTANCE;
        System.out.println("JNA " + Native.VERSION + " wants native " + Native.VERSION_NATIVE);
        System.out.println("abs(-42) = " + c.abs(-42));
        System.out.println("strlen = " + c.strlen("OpenJDK on RISC OS"));
        System.out.println("getpid > 0: " + (c.getpid() > 0));
        System.out.println("getenv(Wimp$ScrapDir) = " + c.getenv("Wimp$ScrapDir"));
        byte[] b = new byte[64];
        c.snprintf(b, b.length, "%d+%d=%d %s", 2, 3, 5, "ok");
        System.out.println("snprintf = " + Native.toString(b));
        Memory m = new Memory(5 * 4);
        int[] v = {5, 1, 4, 2, 3};
        for (int i = 0; i < 5; i++) m.setInt(i * 4, v[i]);
        c.qsort(m, 5, 4, new CLib.Cmp() {
            public int invoke(Pointer x, Pointer y) { return x.getInt(0) - y.getInt(0); }
        });
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 5; i++) s.append(m.getInt(i * 4));
        System.out.println("qsort = " + s);
        System.out.println("JNA old OK");
    }
}
