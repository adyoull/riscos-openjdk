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
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import riscos.wimp.Wimp;

/**
 * M5 stage 1: a Java2D picture in a RISC OS Wimp window. Clicking draws a
 * dot where you clicked; a key types its code; closing the window (or
 * Quit from the Task Manager) ends it. Prints what happens.
 */
public class WimpDemo {
    public static void main(String[] args) throws Exception {
        int secs = args.length > 0 ? Integer.parseInt(args[0]) : 30;
        int task = Wimp.init("Java Wimp demo");
        System.out.println("task " + Integer.toHexString(task));
        if (task == 0) { System.out.println("FAIL Wimp_Initialise"); return; }
        int[] scr = Wimp.screen();
        System.out.println("screen " + scr[0] + "x" + scr[1] + " eig " + scr[2] + "," + scr[3]);

        int W = 480, H = 320;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        int[] px = ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(230, 240, 255), 0, H, new Color(160, 190, 230)));
        g.fillRect(0, 0, W, H);
        g.setColor(new Color(200, 40, 40));
        g.fill(new Ellipse2D.Double(30, 30, 120, 120));
        g.setColor(new Color(40, 150, 60));
        g.fill(new RoundRectangle2D.Double(180, 40, 130, 100, 30, 30));
        g.setColor(new Color(30, 60, 160));
        g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D star = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 2 + i * Math.PI / 5, r = (i % 2 == 0) ? 60 : 25;
            double x = 400 + r * Math.cos(a), y = 95 - r * Math.sin(a);
            if (i == 0) star.moveTo(x, y); else star.lineTo(x, y);
        }
        star.closePath();
        g.draw(star);
        g.setColor(Color.BLACK);
        g.setFont(new Font("Serif", Font.BOLD, 28));
        g.drawString("Java2D on the RISC OS Wimp", 30, 200);
        g.setFont(new Font("SansSerif", Font.PLAIN, 18));
        g.drawString("OpenJDK " + System.getProperty("java.version") + ", " + System.getProperty("os.name"), 30, 235);
        g.setFont(new Font("Monospaced", Font.PLAIN, 16));
        g.drawString("Click to draw, close to quit", 30, 270);

        int win = Wimp.createWindow("Java Wimp demo", 200, 150, W, H);
        System.out.println("window " + Integer.toHexString(win));
        if (win == 0) { System.out.println("FAIL Wimp_CreateWindow"); return; }
        Wimp.update(win, px, W, 0, 0, W, H);

        int[] b = new int[64];
        long end = System.currentTimeMillis() + secs * 1000L;
        int nulls = 0, redraws = 0, clicks = 0, keys = 0;
        boolean quit = false;
        while (!quit && System.currentTimeMillis() < end) {
            int reason = Wimp.poll(b, 10);
            switch (reason) {
                case Wimp.NULL_REASON -> nulls++;
                case Wimp.REDRAW -> redraws++;
                case Wimp.CLOSE -> { System.out.println("close"); quit = true; }
                case Wimp.MOUSE_CLICK -> {
                    clicks++;
                    int[] st = Wimp.windowState(win);
                    int x = (b[0] >> scr[2]) - st[0], y = (scr[1] - (b[1] >> scr[3])) - st[1];
                    System.out.println("click buttons " + b[2] + " at " + x + "," + y);
                    g.setColor(new Color(255, 140, 0));
                    g.fillOval(x - 6, y - 6, 12, 12);
                    Wimp.update(win, px, W, x - 7, y - 7, 14, 14);
                }
                case Wimp.KEY -> {
                    keys++;
                    System.out.println("key " + b[6]);
                }
                case Wimp.MESSAGE, Wimp.MESSAGE_RECORDED -> {
                    if (b[4] == 0) { System.out.println("Message_Quit"); quit = true; }
                }
                default -> {}
            }
        }
        System.out.println("nulls " + nulls + " redraws " + redraws + " clicks " + clicks + " keys " + keys);
        Wimp.deleteWindow(win);
        Wimp.closeDown();
        System.out.println("WIMP DEMO OK");
    }
}
