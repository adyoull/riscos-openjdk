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

import java.lang.invoke.*;
import java.nio.file.*;
public class Rv {
  static int callN(RvI i) { return i.n(); }
  static int mh(MethodHandle h, String s) throws Throwable { return (int) h.invokeExact(s); }
  public static void main(String[] a) throws Throwable {
    MethodHandle h = MethodHandles.lookup().findVirtual(String.class, "length", MethodType.methodType(int.class));
    int npe = 0, ame = 0;
    for (int i = 0; i < 20000; i++) {
      try { mh(h, (i % 100 == 99) ? null : "abc"); } catch (NullPointerException e) { npe++; }
    }
    System.out.println("MH null receiver NPEs: " + npe + " (want 200)");
    RvI c = new RvC();
    for (int i = 0; i < 20000; i++) {
      try { callN(c); } catch (AbstractMethodError e) { ame++; }
    }
    System.out.println("itable AME: " + ame + " (want 20000)");
    int n = 0;
    for (FileStore fs : FileSystems.getDefault().getFileStores()) { n++; System.out.println("store " + fs.name() + " " + fs.type()); }
    System.out.println("file stores: " + n);
    FileStore s = Files.getFileStore(Paths.get(a.length > 0 ? a[0] : "."));
    System.out.println("FileStore of " + (a.length > 0 ? a[0] : ".") + ": " + s.name() + " total=" + s.getTotalSpace() + " usable=" + s.getUsableSpace());
    System.out.println("Rv ALL DONE");
  }
}
