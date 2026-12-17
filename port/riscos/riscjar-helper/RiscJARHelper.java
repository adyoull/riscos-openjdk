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

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.jar.*;
import java.util.zip.*;
import javax.imageio.ImageIO;

/**
 * RiscJAR's helper, run by !RiscJAR in a TaskWindow with !OpenJDK.
 *
 *   info SOURCE OUTDIR   SOURCE is a JAR or a directory holding a Java
 *                        application. Writes OUTDIR.Sprites (if an icon was
 *                        found) and then OUTDIR.Info, lines of key=value:
 *                          main=   the main class (Main-Class)
 *                          mainjar= the JAR holding it (directory: relative)
 *                          cp=     the JARs, ';'-separated (directory:
 *                                  relative, RISC OS style), main JAR first
 *                          icon=   yes or no
 *                          gl=     yes if JOGL is used (needs OpenGL)
 *   icon IMAGE OUTDIR    an image (PNG, JPEG, GIF, BMP) -> OUTDIR.Sprites,
 *                        then OUTDIR.Info with icon=yes (or no)
 *
 * Paths are RISC OS paths. The Sprites file holds !app (34x34), sm!app
 * (18x18) and ic_app (34x34): 32 bits per pixel with a 1 bpp mask, which
 * !RiscJAR renames for the application.
 */
public class RiscJARHelper {
    public static void main(String[] a) throws Exception {
        if (a.length < 3) {
            System.err.println("usage: RiscJARHelper info|icon SOURCE OUTDIR");
            System.exit(2);
        }
        File src = new File(unix(a[1]));
        File out = new File(unix(a[2]));
        out.mkdirs();
        Map<String, String> info = new LinkedHashMap<>();
        BufferedImage icon = null;
        try {
            if (a[0].equals("icon")) {
                icon = ImageIO.read(src);
            } else if (src.isDirectory()) {
                icon = dirInfo(src, info);
            } else {
                icon = jarInfo(src, info, "");
            }
        } catch (Exception e) {
            info.put("error", String.valueOf(e).replace('\n', ' '));
        }
        boolean ok = false;
        if (icon != null) {
            try {
                writeSprites(icon, new File(out, "Sprites"));
                ok = true;
            } catch (Exception e) {
                info.put("error", "icon: " + e);
            }
        }
        info.put("icon", ok ? "yes" : "no");
        // the Info file last, as a whole: !RiscJAR waits for it
        File tmp = new File(out, "Info-new");
        try (PrintWriter w = new PrintWriter(new FileWriter(tmp))) {
            for (Map.Entry<String, String> e : info.entrySet())
                w.println(e.getKey() + "=" + e.getValue());
        }
        Files.move(tmp.toPath(), new File(out, "Info").toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    // ---- RISC OS path -> UnixLib's form: SDFS::ePic.$.A.b/jar -> /SDFS::ePic.$/A/b.jar
    static String unix(String p) {
        if (p.startsWith("/")) return p;
        int d = p.indexOf("$.");
        String head, rest;
        if (d >= 0) {
            head = p.substring(0, d + 1);
            rest = p.substring(d + 2);
        } else if (p.endsWith("$")) {
            return "/" + p;
        } else {
            head = null;
            rest = p;
        }
        StringBuilder s = new StringBuilder(head != null ? "/" + head : "");
        for (String seg : rest.split("\\.")) {
            if (s.length() > 0) s.append('/');
            s.append(seg.replace('/', '.'));
        }
        return s.toString();
    }

    // a relative Unix path -> RISC OS form: lib/foo.jar -> lib.foo/jar
    static String riscos(String rel) {
        StringBuilder s = new StringBuilder();
        for (String seg : rel.split("/")) {
            if (s.length() > 0) s.append('.');
            s.append(seg.replace('.', '/'));
        }
        return s.toString();
    }

    // ---- a JAR: its manifest, JOGL use and an icon inside it
    static BufferedImage jarInfo(File jar, Map<String, String> info, String rel) throws IOException {
        try (JarFile j = new JarFile(jar)) {
            Manifest m = j.getManifest();
            if (m != null) {
                String mc = m.getMainAttributes().getValue("Main-Class");
                if (mc != null) info.put("main", mc.trim());
                String cp = m.getMainAttributes().getValue("Class-Path");
                if (cp != null) info.put("manifestcp", cp.trim());
            }
            info.put("mainjar", rel);
            if (usesJogl(j)) info.put("gl", "yes");
            return bestIcon(j);
        }
    }

    // JOGL in the JAR, or its classes calling JOGL (looked for in up to 400 classes)
    static final byte[][] JOGL = { "com/jogamp/opengl/".getBytes(), "javax/media/opengl/".getBytes() };
    static boolean usesJogl(JarFile j) {
        if (j.getEntry("com/jogamp/opengl/GL.class") != null || j.getEntry("javax/media/opengl/GL.class") != null)
            return true;
        int n = 0;
        for (Enumeration<JarEntry> en = j.entries(); en.hasMoreElements() && n < 400; ) {
            JarEntry e = en.nextElement();
            if (!e.getName().endsWith(".class") || e.getSize() > 256 * 1024) continue;
            n++;
            try (InputStream in = j.getInputStream(e)) {
                byte[] b = in.readAllBytes();
                for (byte[] p : JOGL) if (indexOf(b, p) >= 0) return true;
            } catch (IOException x) { }
        }
        return false;
    }
    static int indexOf(byte[] b, byte[] p) {
        outer:
        for (int i = 0; i + p.length <= b.length; i++) {
            for (int k = 0; k < p.length; k++) if (b[i + k] != p[k]) continue outer;
            return i;
        }
        return -1;
    }

    // the most icon-like picture in a JAR: named icon/logo/app, nearest 64 square
    static BufferedImage bestIcon(ZipFile z) {
        BufferedImage best = null;
        int bestScore = Integer.MAX_VALUE;
        for (Enumeration<? extends ZipEntry> en = z.entries(); en.hasMoreElements(); ) {
            ZipEntry e = en.nextElement();
            String n = e.getName().toLowerCase(Locale.ROOT);
            if (!(n.endsWith(".png") || n.endsWith(".gif") || n.endsWith(".jpg"))) continue;
            String leaf = n.substring(n.lastIndexOf('/') + 1);
            if (!(leaf.contains("icon") || leaf.contains("logo") || leaf.startsWith("app"))) continue;
            if (e.getSize() > 512 * 1024) continue;
            try (InputStream in = z.getInputStream(e)) {
                BufferedImage im = ImageIO.read(in);
                int s = score(im, leaf);
                if (s < bestScore) { bestScore = s; best = im; }
            } catch (Exception x) { /* not a picture we can read */ }
        }
        return best;
    }

    static int score(BufferedImage im, String leaf) {
        if (im == null) return Integer.MAX_VALUE;
        int w = im.getWidth(), h = im.getHeight();
        if (w < 16 || h < 16) return Integer.MAX_VALUE;
        int s = Math.abs(Math.max(w, h) - 64) + 4 * Math.abs(w - h);
        if (w < 32) s += 200;
        if (leaf.contains("icon")) s -= 20;
        return s;
    }

    // ---- a directory: its JARs (main first) and an icon
    static BufferedImage dirInfo(File dir, Map<String, String> info) throws IOException {
        Path root = dir.toPath();
        List<Path> jars = new ArrayList<>();
        List<Path> pics = new ArrayList<>();
        try (java.util.stream.Stream<Path> w = Files.walk(root, 5)) {
            w.filter(Files::isRegularFile).forEach(p -> {
                String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                if (n.endsWith(".jar")) jars.add(p);
                else if ((n.endsWith(".png") || n.endsWith(".gif") || n.endsWith(".jpg"))
                         && (n.contains("icon") || n.contains("logo"))) pics.add(p);
            });
        }
        // the main JAR: one with a Main-Class, the shallowest, then named like the directory
        Path main = null;
        String mainClass = null;
        int bestDepth = Integer.MAX_VALUE;
        String dn = dir.getName().toLowerCase(Locale.ROOT);
        jars.sort(Comparator.comparingInt((Path p) -> root.relativize(p).getNameCount())
                  .thenComparing(p -> dn.startsWith(stem(p)) ? 0 : 1));
        for (Path p : jars) {
            try (JarFile j = new JarFile(p.toFile())) {
                Manifest m = j.getManifest();
                String mc = m == null ? null : m.getMainAttributes().getValue("Main-Class");
                int depth = root.relativize(p).getNameCount();
                if (mc != null && depth < bestDepth) {
                    main = p;
                    mainClass = mc.trim();
                    bestDepth = depth;
                }
                if (!info.containsKey("gl") && usesJogl(j)) info.put("gl", "yes");
            } catch (IOException e) { /* not a JAR */ }
        }
        if (mainClass != null) info.put("main", mainClass);
        StringBuilder cp = new StringBuilder();
        if (main != null) {
            info.put("mainjar", riscos(root.relativize(main).toString()));
            cp.append(riscos(root.relativize(main).toString()));
        }
        for (Path p : jars) {
            if (p.equals(main)) continue;
            // our JOGL (made for RISC OS) is used instead of a bundled one
            String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
            if (n.startsWith("jogl") || n.startsWith("gluegen")) { info.put("gl", "yes"); continue; }
            if (cp.length() > 0) cp.append(';');
            cp.append(riscos(root.relativize(p).toString()));
        }
        info.put("cp", cp.toString());
        // an icon: a picture file in the directory, else inside the main JAR
        BufferedImage best = null;
        int bestScore = Integer.MAX_VALUE;
        for (Path p : pics) {
            try {
                BufferedImage im = ImageIO.read(p.toFile());
                int s = score(im, p.getFileName().toString().toLowerCase(Locale.ROOT));
                if (s < bestScore) { bestScore = s; best = im; }
            } catch (Exception e) { }
        }
        if (best == null && main != null) {
            try (JarFile j = new JarFile(main.toFile())) { best = bestIcon(j); }
        }
        return best;
    }

    static String stem(Path p) {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        int i = n.indexOf('-');
        if (i < 0) i = n.indexOf('.');
        return i > 0 ? n.substring(0, i) : n;
    }

    // ---- sprites ----
    static BufferedImage scale(BufferedImage src, int size) {
        // fit inside size x size, centred, keeping the shape
        int w = src.getWidth(), h = src.getHeight();
        double f = Math.min((double)size / w, (double)size / h);
        int nw = Math.max(1, (int)Math.round(w * f)), nh = Math.max(1, (int)Math.round(h * f));
        // shrink in halves for a smooth result
        BufferedImage cur = src;
        int cw = w, ch = h;
        while (cw / 2 >= nw && ch / 2 >= nh) {
            cw /= 2; ch /= 2;
            BufferedImage t = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = t.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(cur, 0, 0, cw, ch, null);
            g.dispose();
            cur = t;
        }
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(cur, (size - nw) / 2, (size - nh) / 2, nw, nh, null);
        g.dispose();
        return out;
    }

    static void writeSprites(BufferedImage src, File f) throws IOException {
        List<byte[]> sprites = new ArrayList<>();
        sprites.add(sprite("!app", scale(src, 34)));
        sprites.add(sprite("sm!app", scale(src, 18)));
        sprites.add(sprite("ic_app", scale(src, 34)));
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        // a sprite file: the area's control block without its first word
        int total = 12;
        for (byte[] s : sprites) total += s.length;
        le(b, sprites.size());
        le(b, 16);              // offset to the first sprite (from the area's start)
        le(b, total + 4);       // offset to free space
        for (byte[] s : sprites) b.write(s);
        Files.write(f.toPath(), b.toByteArray());
    }

    // one 32 bpp sprite (90 dpi, mode word type 6) with a 1 bpp mask
    static byte[] sprite(String name, BufferedImage im) throws IOException {
        int w = im.getWidth(), h = im.getHeight();
        int maskRow = ((w + 31) / 32) * 4;
        int image = w * 4 * h, mask = maskRow * h;
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        le(b, 44 + image + mask);            // offset to the next sprite
        byte[] nm = new byte[12];
        byte[] nb = name.getBytes("ISO-8859-1");
        System.arraycopy(nb, 0, nm, 0, Math.min(12, nb.length));
        b.write(nm);
        le(b, w - 1);                        // width in words - 1
        le(b, h - 1);                        // height - 1
        le(b, 0);                            // first bit used
        le(b, 31);                           // last bit used
        le(b, 44);                           // offset to the image
        le(b, 44 + image);                   // offset to the mask
        le(b, (6 << 27) | (90 << 14) | (90 << 1) | 1);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int p = im.getRGB(x, y);
                int r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, bl = p & 0xFF;
                le(b, r | (g << 8) | (bl << 16));     // &00BBGGRR
            }
        for (int y = 0; y < h; y++) {
            byte[] row = new byte[maskRow];
            for (int x = 0; x < w; x++)
                if (((im.getRGB(x, y) >>> 24) & 0xFF) >= 128)
                    row[x >> 3] |= (byte)(1 << (x & 7));
            b.write(row);
        }
        return b.toByteArray();
    }

    static void le(OutputStream o, int v) throws IOException {
        o.write(v); o.write(v >> 8); o.write(v >> 16); o.write(v >> 24);
    }
}
