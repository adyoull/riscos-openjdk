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

import java.io.*;
import java.util.*;
public class Proc {
    public static void main(String[] a) throws Exception {
        String kid = a[0];
        ProcessBuilder pb = new ProcessBuilder(kid, "one", "two words");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes()).trim();
        String err = new String(p.getErrorStream().readAllBytes()).trim();
        int rc = p.waitFor();
        System.out.println("stdout: " + out);
        System.out.println("stderr: " + err);
        System.out.println("exit: " + rc + " (expect 7)");
        Process q = new ProcessBuilder(kid, "merged").redirectErrorStream(true).start();
        String both = new String(q.getInputStream().readAllBytes()).trim().replace('\n', '|');
        System.out.println("merged: " + both + ", exit " + q.waitFor());
        boolean ok = out.equals("kid says hi: [one] [two words]") && err.equals("kid to stderr") && rc == 7;
        try { new ProcessBuilder(kid + "-missing").start(); System.out.println("missing: started?!"); ok = false; }
        catch (IOException e) { System.out.println("missing: IOException ok (" + e.getMessage() + ")"); }
        System.out.println(ok ? "PROC OK" : "PROC FAILED");
    }
}
