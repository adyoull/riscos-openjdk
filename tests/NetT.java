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
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.util.*;

public class NetT {
  static int fails = 0;
  static void ok(boolean c, String what) { System.out.println((c ? "ok   " : "FAIL ") + what); if (!c) fails++; }

  // One step per run (argument 1-7, or all), with a watchdog: a step that
  // hangs ends the JVM after 30 s with its name, instead of holding the
  // machine.
  public static void main(String[] a) throws Exception {
    String step = a.length > 0 ? a[0] : "all";
    Thread dog = new Thread(() -> {
      try { Thread.sleep(30000); } catch (InterruptedException e) { return; }
      System.out.println("TIMEOUT in step " + step); System.out.flush();
      Runtime.getRuntime().halt(3);
    });
    dog.setDaemon(true); dog.start();
    System.out.println("step " + step);
    run(step);
    System.out.println(fails == 0 ? "NET STEP " + step + " OK" : "NET STEP " + step + " FAILED: " + fails);
    System.exit(fails == 0 ? 0 : 1);
  }
  static boolean want(String step, int n) { return step.equals("all") || step.equals(String.valueOf(n)); }

  static void run(String step) throws Exception {
    InetAddress lo = InetAddress.getByName("127.0.0.1");
    if (want(step, 1)) {
    // 1. interfaces
    List<NetworkInterface> nis = Collections.list(NetworkInterface.getNetworkInterfaces());
    for (NetworkInterface ni : nis) {
      byte[] mac = null; int mtu = -1;
      try { mac = ni.getHardwareAddress(); mtu = ni.getMTU(); } catch (SocketException e) { System.out.println("  " + ni.getName() + ": " + e); }
      StringBuilder m = new StringBuilder();
      if (mac != null) for (byte b : mac) m.append(String.format("%02x:", b));
      System.out.println("  if " + ni.getName() + " index=" + ni.getIndex() + " up=" + ni.isUp() + " loop=" + ni.isLoopback()
          + " mtu=" + mtu + " mac=" + (mac == null ? "none" : m.substring(0, m.length() - 1)) + " addrs=" + ni.getInterfaceAddresses());
    }
    ok(!nis.isEmpty(), "NetworkInterface: " + nis.size() + " interface(s)");
    }

    if (want(step, 2)) {
    // 2. TCP loopback, blocking, 256 KB echoed by a server thread
    try (ServerSocket ss = new ServerSocket(0, 5, lo)) {
      Thread srv = new Thread(() -> {
        try (Socket s = ss.accept()) { s.getInputStream().transferTo(s.getOutputStream()); } catch (IOException e) { System.out.println("  server: " + e); }
      });
      srv.start();
      byte[] data = new byte[256 * 1024]; new Random(1).nextBytes(data);
      try (Socket c = new Socket(lo, ss.getLocalPort())) {
        Thread w = new Thread(() -> { try { c.getOutputStream().write(data); c.shutdownOutput(); } catch (IOException e) { System.out.println("  writer: " + e); } });
        w.start();
        byte[] back = c.getInputStream().readAllBytes();
        w.join();
        ok(Arrays.equals(data, back), "TCP loopback echo " + back.length + " bytes");
      }
      srv.join();
    }

    }
    if (want(step, 3)) {
    // 3. UDP loopback
    try (DatagramSocket r = new DatagramSocket(0, lo); DatagramSocket s = new DatagramSocket()) {
      byte[] msg = "hello udp".getBytes();
      s.send(new DatagramPacket(msg, msg.length, lo, r.getLocalPort()));
      r.setSoTimeout(5000);
      DatagramPacket p = new DatagramPacket(new byte[100], 100);
      r.receive(p);
      ok(new String(p.getData(), 0, p.getLength()).equals("hello udp"), "UDP loopback");
    }

    }
    if (want(step, 4)) {
    // 4. Selector: non-blocking server, 3 clients, echo through select()
    try (Selector sel = Selector.open(); ServerSocketChannel ssc = ServerSocketChannel.open()) {
      System.out.println("  selector: " + sel.getClass().getName());
      ssc.bind(new InetSocketAddress(lo, 0)); ssc.configureBlocking(false);
      ssc.register(sel, SelectionKey.OP_ACCEPT);
      int port = ((InetSocketAddress) ssc.getLocalAddress()).getPort();
      List<SocketChannel> cl = new ArrayList<>();
      for (int i = 0; i < 3; i++) { SocketChannel c = SocketChannel.open(new InetSocketAddress(lo, port)); c.write(ByteBuffer.wrap(("msg" + i).getBytes())); cl.add(c); }
      int echoed = 0; long end = System.currentTimeMillis() + 10000;
      while (echoed < 3 && System.currentTimeMillis() < end) {
        if (sel.select(1000) == 0) continue;
        for (Iterator<SelectionKey> it = sel.selectedKeys().iterator(); it.hasNext(); ) {
          SelectionKey k = it.next(); it.remove();
          if (k.isAcceptable()) { SocketChannel c = ssc.accept(); c.configureBlocking(false); c.register(sel, SelectionKey.OP_READ); }
          else if (k.isReadable()) { SocketChannel c = (SocketChannel) k.channel(); ByteBuffer b = ByteBuffer.allocate(64); int n = c.read(b); if (n > 0) { b.flip(); c.write(b); echoed++; } else if (n < 0) { k.cancel(); c.close(); } }
        }
      }
      int got = 0;
      for (int i = 0; i < 3; i++) { ByteBuffer b = ByteBuffer.allocate(64); cl.get(i).read(b); if (new String(b.array(), 0, b.position()).equals("msg" + i)) got++; cl.get(i).close(); }
      ok(echoed == 3 && got == 3, "Selector echo: " + echoed + " echoed, " + got + " back");
      // wakeup from another thread
      Thread wk = new Thread(() -> { try { Thread.sleep(300); } catch (InterruptedException e) {} sel.wakeup(); });
      long t0 = System.currentTimeMillis(); wk.start(); sel.select(10000); long dt = System.currentTimeMillis() - t0; wk.join();
      ok(dt < 5000, "Selector.wakeup after " + dt + " ms");
    }

    }
    if (want(step, 5)) {
    // 5. read timeout
    try (ServerSocket ss = new ServerSocket(0, 5, lo); Socket c = new Socket(lo, ss.getLocalPort()); Socket s = ss.accept()) {
      c.setSoTimeout(500); long t0 = System.currentTimeMillis();
      try { c.getInputStream().read(); ok(false, "read timeout"); }
      catch (SocketTimeoutException e) { ok(true, "read timeout after " + (System.currentTimeMillis() - t0) + " ms"); }
    }

    }
    if (want(step, 6)) {
    // 6. close a socket another thread is blocked in accept() on
    ServerSocket ss6 = new ServerSocket(0, 5, lo);
    Thread acc = new Thread(() -> { try { ss6.accept(); System.out.println("  accept returned?"); } catch (IOException e) { System.out.println("  accept: " + e.getClass().getSimpleName() + ": " + e.getMessage()); } });
    acc.start(); Thread.sleep(500);
    long t6 = System.currentTimeMillis(); ss6.close(); acc.join(5000);
    ok(!acc.isAlive(), "close() wakes a thread blocked in accept (" + (System.currentTimeMillis() - t6) + " ms)");

    }
    if (want(step, 7)) {
    // 7. outside world (information only)
    try {
      InetAddress ex = InetAddress.getByName("example.com");
      System.out.println("  DNS example.com -> " + ex.getHostAddress());
      try (Socket h = new Socket()) {
        h.connect(new InetSocketAddress(ex, 80), 5000); h.setSoTimeout(5000);
        h.getOutputStream().write("HEAD / HTTP/1.0\r\nHost: example.com\r\n\r\n".getBytes());
        String line = new BufferedReader(new InputStreamReader(h.getInputStream())).readLine();
        System.out.println("  HTTP: " + line);
      }
    } catch (IOException e) { System.out.println("  outside: " + e); }

    }
  }
}
