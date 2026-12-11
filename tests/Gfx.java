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
import java.awt.geom.*;
import java.awt.image.*;
import java.awt.color.ColorSpace;
import java.io.*;
import javax.imageio.ImageIO;

public class Gfx {
  static int fails = 0;
  static void ok(boolean c, String what) { System.out.println((c ? "ok   " : "FAIL ") + what); System.out.flush(); if (!c) fails++; }

  public static void main(String[] a) throws Exception {
    String step = a[0]; String dir = a[1];
    Thread dog = new Thread(() -> {
      try { Thread.sleep(120000); } catch (InterruptedException e) { return; }
      System.out.println("TIMEOUT in step " + step); System.out.flush(); Runtime.getRuntime().halt(3);
    });
    dog.setDaemon(true); dog.start();
    System.setProperty("java.awt.headless", "true");
    long t0 = System.currentTimeMillis();
    try { run(step, dir, a); } catch (Throwable t) { ok(false, step + ": " + t); t.printStackTrace(System.out); }
    System.out.println((fails == 0 ? "GFX STEP " + step + " OK" : "GFX STEP " + step + " FAILED") + " (" + (System.currentTimeMillis() - t0) + " ms)");
    System.exit(fails == 0 ? 0 : 1);
  }

  static BufferedImage canvas(int w, int h) {
    BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = im.createGraphics();
    g.setColor(Color.WHITE); g.fillRect(0, 0, w, h); g.dispose();
    return im;
  }

  static void run(String step, String dir, String[] a) throws Exception {
    switch (step) {
      case "draw" -> {
        BufferedImage im = canvas(400, 300);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(0x2a, 0x7a, 0x2a), 400, 0, new Color(0xb0, 0xe0, 0x60)));
        g.fillRect(0, 0, 400, 60);
        g.setColor(new Color(200, 30, 30)); g.fill(new Ellipse2D.Double(30, 90, 140, 140));
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f));
        g.setColor(new Color(30, 60, 200)); g.fill(new RoundRectangle2D.Double(110, 120, 180, 120, 30, 30));
        g.setComposite(AlphaComposite.SrcOver);
        g.setStroke(new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Color.BLACK);
        Path2D p = new Path2D.Double(); p.moveTo(300, 100); p.curveTo(380, 60, 400, 220, 320, 270); g.draw(p);
        g.rotate(Math.toRadians(20), 330, 200); g.setColor(Color.ORANGE); g.fillRect(310, 180, 40, 40);
        g.dispose();
        File f = new File(dir, "gfx_draw.png");
        ok(ImageIO.write(im, "png", f), "Java2D shapes, gradient, alpha, stroke, transform -> " + f.getName() + " (" + f.length() + " bytes)");
        int c = im.getRGB(100, 160) & 0xffffff;      // inside the red circle only
        int m = im.getRGB(150, 180) & 0xffffff;      // red under half-blue
        System.out.printf("  pixels: circle %06x, overlap %06x%n", c, m);
        ok(c == 0xc81e1e && ((m >> 16) & 0xff) > 90 && (m & 0xff) > 90, "pixel values");
      }
      case "image" -> {
        BufferedImage src = ImageIO.read(new File(dir, "gfx_draw.png"));
        ok(src != null && src.getWidth() == 400, "PNG read back");
        BufferedImage rgb = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
        rgb.createGraphics().drawImage(src, 0, 0, null);
        File j = new File(dir, "gfx_draw.jpg");
        ok(ImageIO.write(rgb, "jpg", j), "JPEG write (" + j.length() + " bytes)");
        BufferedImage jb = ImageIO.read(j);
        ok(jb != null && jb.getHeight() == 300, "JPEG read");
        BufferedImage grey = new ColorConvertOp(ColorSpace.getInstance(ColorSpace.CS_GRAY), null).filter(rgb, null);
        ok(grey.getRaster().getNumBands() == 1, "ColorConvertOp to grey (lcms)");
        BufferedImage half = new AffineTransformOp(AffineTransform.getScaleInstance(0.5, 0.5), AffineTransformOp.TYPE_BILINEAR).filter(rgb, null);
        ok(half.getWidth() == 200, "AffineTransformOp bilinear scale (mlib)");
        ImageIO.write(grey, "png", new File(dir, "gfx_grey.png"));
      }
      case "fonts" -> {
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        String[] fams = ge.getAvailableFontFamilyNames();
        System.out.println("  " + fams.length + " families: " + String.join(", ", java.util.Arrays.copyOf(fams, Math.min(fams.length, 40))));
        BufferedImage im = canvas(520, 260);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.BLACK);
        int y = 40;
        for (String n : new String[] {Font.DIALOG, Font.SANS_SERIF, Font.SERIF, Font.MONOSPACED}) {
          Font f = new Font(n, Font.PLAIN, 22);
          g.setFont(f);
          g.drawString(n + ": The quick brown fox 0123", 10, y);
          System.out.println("  " + n + " -> " + f.getFontName() + " / " + f.getFamily());
          y += 50;
        }
        g.dispose();
        ImageIO.write(im, "png", new File(dir, "gfx_fonts.png"));
        ok(fams.length > 0, "fonts found and text drawn -> gfx_fonts.png");
      }
      case "fontfile" -> {
        BufferedImage im = canvas(640, 70 * (a.length - 2) + 20);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.BLACK);
        int y = 55;
        for (int i = 2; i < a.length; i++) {
          Font f = Font.createFont(Font.TRUETYPE_FONT, new File(a[i])).deriveFont(32f);
          g.setFont(f);
          g.drawString(f.getFamily() + ": Hello RISC OS", 10, y);
          System.out.println("  " + a[i] + " -> " + f.getFontName() + " (" + f.getNumGlyphs() + " glyphs)");
          y += 70;
        }
        g.dispose();
        ImageIO.write(im, "png", new File(dir, "gfx_fontfile.png"));
        ok(true, "Font.createFont from files and text drawn -> gfx_fontfile.png");
      }
      default -> ok(false, "unknown step " + step);
    }
  }
}
