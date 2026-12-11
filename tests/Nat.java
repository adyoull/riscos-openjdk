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

import java.lang.management.*;
import java.util.prefs.*;
import java.rmi.registry.*;
import java.rmi.server.UnicastRemoteObject;

public class Nat {
  static int fails = 0;
  static void ok(boolean c, String what) { System.out.println((c ? "ok   " : "FAIL ") + what); System.out.flush(); if (!c) fails++; }

  public static void main(String[] a) throws Exception {
    String step = a[0];
    Thread dog = new Thread(() -> {
      try { Thread.sleep(60000); } catch (InterruptedException e) { return; }
      System.out.println("TIMEOUT in step " + step); System.out.flush(); Runtime.getRuntime().halt(3);
    });
    dog.setDaemon(true); dog.start();
    long t0 = System.currentTimeMillis();
    try { run(step); } catch (Throwable t) { ok(false, step + ": " + t); t.printStackTrace(System.out); }
    System.out.println((fails == 0 ? "NAT STEP " + step + " OK" : "NAT STEP " + step + " FAILED") + " (" + (System.currentTimeMillis() - t0) + " ms)");
    System.exit(fails == 0 ? 0 : 1);
  }

  static void run(String step) throws Exception {
    switch (step) {
      case "prefs" -> {
        System.out.println("  user.home=" + System.getProperty("user.home") + " userRoot=" + System.getProperty("java.util.prefs.userRoot"));
        Preferences p = Preferences.userRoot().node("riscostest");
        p.put("colour", "green"); p.putInt("count", 42); p.flush();
        p.sync();
        ok("green".equals(p.get("colour", "?")) && p.getInt("count", 0) == 42, "java.prefs put, flush, sync, get (" + p.absolutePath() + ")");
        p.removeNode(); Preferences.userRoot().flush();
        ok(!Preferences.userRoot().nodeExists("riscostest"), "java.prefs removeNode");
      }
      case "mgmt" -> {
        RuntimeMXBean rt = ManagementFactory.getRuntimeMXBean();
        MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
        ThreadMXBean th = ManagementFactory.getThreadMXBean();
        System.out.println("  vm " + rt.getVmName() + " " + rt.getVmVersion() + ", uptime " + rt.getUptime() + " ms, pid " + rt.getPid());
        System.out.println("  heap " + mem.getHeapMemoryUsage());
        System.out.println("  threads " + th.getThreadCount() + " (peak " + th.getPeakThreadCount() + "), cpu time supported " + th.isCurrentThreadCpuTimeSupported());
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans())
          System.out.println("  gc " + gc.getName() + " count " + gc.getCollectionCount() + " time " + gc.getCollectionTime() + " ms");
        var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        System.out.println("  os " + os.getName() + " " + os.getArch() + " " + os.getVersion() + ", cpus " + os.getAvailableProcessors()
            + ", memory " + (os.getTotalMemorySize() >> 20) + " MB total, " + (os.getFreeMemorySize() >> 20) + " MB free, load " + os.getSystemLoadAverage()
            + ", process cpu " + os.getProcessCpuTime() / 1000000 + " ms");
        var hs = ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class);
        System.out.println("  MaxHeapSize " + hs.getVMOption("MaxHeapSize").getValue());
        ok(rt.getUptime() > 0 && mem.getHeapMemoryUsage().getUsed() > 0 && th.getThreadCount() > 0 && os.getTotalMemorySize() > 0, "java.management and jdk.management beans");
      }
      case "rmi" -> {
        Registry reg = LocateRegistry.createRegistry(0 == 0 ? 10990 : 0);
        RmiHelloImpl impl = new RmiHelloImpl();
        RmiHello stub = (RmiHello) UnicastRemoteObject.exportObject(impl, 0);
        reg.rebind("hello", stub);
        RmiHello remote = (RmiHello) LocateRegistry.getRegistry("127.0.0.1", 10990).lookup("hello");
        String r = remote.hello("Java");
        ok("hello Java from RISC OS".equals(r), "java.rmi registry, export, lookup, call: " + r);
        UnicastRemoteObject.unexportObject(impl, true);
        UnicastRemoteObject.unexportObject(reg, true);
      }
      default -> ok(false, "unknown step " + step);
    }
  }
}
