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
public class Pb {
  static void run(String... cmd) {
    try {
      Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
      String out = new String(p.getInputStream().readAllBytes()).trim();
      System.out.println(String.join(" ", cmd) + ": started, exit " + p.waitFor() + ", output [" + out + "]");
    } catch (IOException e) {
      System.out.println(String.join(" ", cmd) + ": IOException (" + e.getMessage() + ")");
    } catch (InterruptedException e) { System.out.println("interrupted"); }
  }
  public static void main(String[] a) {
    run("nosuchcmd");                       // want IOException
    run("nosuchcmd", "x");                  // with arguments too
    run("Echo", "hello from Echo");         // a module command: want it to start
    run(a[0]);                              // the kid by full path: want exit 7
    ProcessBuilder pb = new ProcessBuilder("nosuchcmd");
    pb.environment().put("PBTEST", "1");    // the modified-environment path
    try { pb.start(); System.out.println("env: started (wrong)"); }
    catch (IOException e) { System.out.println("env: IOException (" + e.getMessage() + ")"); }
    System.out.println("PB DONE");
  }
}
