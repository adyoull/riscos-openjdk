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
import java.net.http.*;
import java.nio.charset.Charset;
import java.nio.file.*;
import java.util.*;
import java.util.logging.*;

public class Mods {
  static int fails = 0;
  static void ok(boolean c, String what) { System.out.println((c ? "ok   " : "FAIL ") + what); System.out.flush(); if (!c) fails++; }

  // One step per run, with a watchdog (javac gets longer).
  public static void main(String[] a) throws Exception {
    String step = a[0]; String dir = a.length > 1 ? a[1] : ".";
    int limit = step.equals("javac") ? 600 : 60;
    Thread dog = new Thread(() -> {
      try { Thread.sleep(limit * 1000L); } catch (InterruptedException e) { return; }
      System.out.println("TIMEOUT in step " + step); System.out.flush(); Runtime.getRuntime().halt(3);
    });
    dog.setDaemon(true); dog.start();
    long t0 = System.currentTimeMillis();
    try { run(step, dir); } catch (Throwable t) { ok(false, step + ": " + t); t.printStackTrace(System.out); }
    System.out.println((fails == 0 ? "MODS STEP " + step + " OK" : "MODS STEP " + step + " FAILED") + " (" + (System.currentTimeMillis() - t0) + " ms)");
    System.exit(fails == 0 ? 0 : 1);
  }

  static void run(String step, String dir) throws Exception {
    switch (step) {
      case "logging" -> {
        Logger log = Logger.getLogger("riscos.test");
        List<String> got = new ArrayList<>();
        log.addHandler(new ListHandler(got));
        log.info("hello"); log.fine("hidden"); log.warning("careful");
        ok(got.equals(List.of("INFO:hello", "WARNING:careful")), "java.logging " + got);
      }
      case "xml" -> {
        var db = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder();
        var doc = db.parse(new ByteArrayInputStream("<a><b n='1'>x</b><b n='2'>y</b></a>".getBytes()));
        var xp = javax.xml.xpath.XPathFactory.newInstance().newXPath();
        String v = xp.evaluate("/a/b[@n='2']", doc);
        var sw = new StringWriter();
        javax.xml.transform.TransformerFactory.newInstance().newTransformer()
          .transform(new javax.xml.transform.dom.DOMSource(doc), new javax.xml.transform.stream.StreamResult(sw));
        ok(v.equals("y") && sw.toString().contains("<b n=\"1\">x</b>"), "java.xml DOM, XPath, transform");
      }
      case "http" -> {
        HttpClient c = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10)).build();
        HttpResponse<String> r = c.send(HttpRequest.newBuilder(URI.create("http://example.com/")).build(), HttpResponse.BodyHandlers.ofString());
        ok(r.statusCode() == 200 && r.body().contains("Example Domain"), "java.net.http plain HTTP " + r.statusCode() + ", " + r.body().length() + " chars");
      }
      case "https" -> {
        HttpClient c = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10)).build();
        HttpResponse<String> r = c.send(HttpRequest.newBuilder(URI.create("https://example.com/")).build(), HttpResponse.BodyHandlers.ofString());
        var ssl = r.sslSession().orElse(null);
        ok(r.statusCode() == 200 && r.body().contains("Example Domain"), "java.net.http HTTPS " + r.statusCode() + " " + r.version() + (ssl == null ? "" : " " + ssl.getProtocol() + " " + ssl.getCipherSuite()));
        HttpURLConnection u = (HttpURLConnection) URI.create("https://www.riscosopen.org/").toURL().openConnection();
        u.setConnectTimeout(10000); u.setReadTimeout(10000);
        ok(u.getResponseCode() / 100 == 2 || u.getResponseCode() / 100 == 3, "HttpsURLConnection riscosopen.org " + u.getResponseCode());
      }
      case "server" -> {
        var srv = com.sun.net.httpserver.HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        srv.createContext("/hi", ex -> { byte[] b = "hello from RISC OS".getBytes(); ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close(); });
        srv.start();
        try {
          HttpClient c = HttpClient.newHttpClient();
          String body = c.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + srv.getAddress().getPort() + "/hi")).build(), HttpResponse.BodyHandlers.ofString()).body();
          ok(body.equals("hello from RISC OS"), "jdk.httpserver + HttpClient on loopback");
        } finally { srv.stop(0); }
      }
      case "zipfs" -> {
        Path z = Paths.get(dir, "modtest.zip"); Files.deleteIfExists(z);
        try (FileSystem fs = FileSystems.newFileSystem(z, Map.of("create", "true"))) {
          Files.writeString(fs.getPath("/hello.txt"), "zipped text");
          Files.createDirectories(fs.getPath("/sub"));
          Files.writeString(fs.getPath("/sub/two.txt"), "second");
        }
        String back;
        try (FileSystem fs = FileSystems.newFileSystem(z)) { back = Files.readString(fs.getPath("/sub/two.txt")) + "|" + Files.readString(fs.getPath("/hello.txt")); }
        ok(back.equals("second|zipped text"), "jdk.zipfs write and read back (" + Files.size(z) + " bytes)");
        Files.delete(z);
      }
      case "charsets" -> {
        boolean all = true;
        for (String n : List.of("Big5", "Shift_JIS", "IBM037", "x-RISCOS-Latin1-ignored")) {
          boolean s = Charset.isSupported(n); System.out.println("  " + n + ": " + s); if (!n.startsWith("x-RISCOS")) all &= s;
        }
        ok(all && new String("中文".getBytes("Big5"), "Big5").equals("中文"), "jdk.charsets");
        ok(java.sql.Date.valueOf("2026-12-11").toString().equals("2026-12-11"), "java.sql");
      }
      case "dns" -> {
        var env = new Hashtable<String, String>(); env.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
        env.put("java.naming.provider.url", "dns://1.1.1.1");
        var ctx = new javax.naming.directory.InitialDirContext(env);
        var at = ctx.getAttributes("example.com", new String[] {"A"}).get("A");
        ok(at != null && at.size() > 0, "JNDI DNS (jdk.naming.dns) example.com A = " + at);
      }
      case "javac" -> {
        Path src = Paths.get(dir, "Gen.java");
        Files.writeString(src, "public class Gen { public static String hi() { return \"compiled on RISC OS\"; } }");
        var jc = javax.tools.ToolProvider.getSystemJavaCompiler();
        ok(jc != null, "javax.tools.ToolProvider finds javac");
        long t = System.currentTimeMillis();
        int rc = jc.run(null, System.out, System.out, "-d", dir, src.toString());
        System.out.println("  javac took " + (System.currentTimeMillis() - t) + " ms");
        ok(rc == 0, "javac exit " + rc);
        try (var cl = new URLClassLoader(new URL[] { Paths.get(dir).toUri().toURL() })) {
          Object r = cl.loadClass("Gen").getMethod("hi").invoke(null);
          ok("compiled on RISC OS".equals(r), "load and run the compiled class: " + r);
        }
        Files.deleteIfExists(src); Files.deleteIfExists(Paths.get(dir, "Gen.class"));
      }
      default -> ok(false, "unknown step " + step);
    }
  }
}

// Top level, not anonymous: '$' can't be in a RISC OS file name.
class ListHandler extends Handler {
  final List<String> got;
  ListHandler(List<String> got) { this.got = got; }
  public void publish(LogRecord r) { got.add(r.getLevel() + ":" + r.getMessage()); }
  public void flush() {}
  public void close() {}
}
