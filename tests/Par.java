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

public class Par {
    static int fib(int n) { return n < 2 ? n : fib(n - 1) + fib(n - 2); }
    static long work(int jobs) throws Exception {
        final int[] out = new int[jobs];
        Thread[] t = new Thread[jobs];
        long t0 = System.nanoTime();
        for (int i = 0; i < jobs; i++) {
            final int k = i;
            t[i] = new Thread(() -> { int s = 0; for (int r = 0; r < 16 / jobs; r++) s += fib(30); out[k] = s; }, "par" + i);
            t[i].start();
        }
        for (Thread x : t) x.join();
        long ms = (System.nanoTime() - t0) / 1000000;
        int sum = 0; for (int v : out) sum += v;
        System.out.println(jobs + " thread(s): 16 x fib(30) = " + sum + " in " + ms + " ms");
        return ms;
    }
    public static void main(String[] a) throws Exception {
        System.out.println("availableProcessors = " + Runtime.getRuntime().availableProcessors());
        work(1);                       // warm-up, gets fib compiled
        long one = work(1), four = work(4);
        System.out.printf("speed-up with 4 threads: %.2f%n", (double) one / four);
    }
}
