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
import java.awt.event.*;
import javax.swing.*;

/**
 * M5: resizing (the toggle-size icon) and the scroll wheel on the RISC OS
 * toolkit: a JScrollPane with a long JTextArea. Logs resizes, wheel events
 * and which threads run where. Exits on close or after the given seconds.
 */
public class SwingDemo3 {
    static volatile int edtTicks, paints;
    static volatile long lastTick = System.currentTimeMillis();

    static void log(String s) { System.out.println(s); System.out.flush(); }

    public static void main(String[] args) throws Exception {
        int secs = args.length > 0 ? Integer.parseInt(args[0]) : 90;
        log("OpenJDK$MWC workers: " + System.getenv("OpenJDK$MWC"));
        String dump = System.getProperty("swingdemo.dump");
        if (dump != null) {
            // every 5 s: when the EDT last ran a timer tick, then all stacks
            Thread wd = new Thread(() -> {
                for (int n = 1; ; n++) {
                    try { Thread.sleep(5000); } catch (InterruptedException e) { return; }
                    StringBuilder sb = new StringBuilder("dump " + n + ": EDT ticks " + edtTicks
                        + ", last tick " + (System.currentTimeMillis() - lastTick) + " ms ago, paints " + paints + "\n");
                    for (var e : Thread.getAllStackTraces().entrySet()) {
                        Thread t = e.getKey();
                        sb.append("\"").append(t.getName()).append("\" ").append(t.getState()).append('\n');
                        for (StackTraceElement el : e.getValue()) sb.append("    at ").append(el).append('\n');
                    }
                    try (java.io.FileWriter w = new java.io.FileWriter(dump, true)) {
                        w.write(sb.toString());
                    } catch (java.io.IOException ex) { }
                }
            }, "watchdog");
            wd.setDaemon(true);
            wd.start();
        }
        SwingUtilities.invokeAndWait(SwingDemo3::build);
        new javax.swing.Timer(500, e -> { edtTicks++; lastTick = System.currentTimeMillis(); }).start();
        // some work on another thread meanwhile (on a worker with OpenJDK$MWC)
        Thread worker = new Thread(() -> {
            long t0 = System.nanoTime(); long s = 0;
            for (int i = 0; i < 30_000_000; i++) s += i % 7;
            log("worker thread sum " + s + " in " + (System.nanoTime() - t0) / 1_000_000 + " ms");
        }, "work");
        worker.start();
        Thread.sleep(secs * 1000L);
        log("SWING DEMO3 OK (timeout)");
        System.exit(0);
    }

    static void build() {
        JFrame f = new JFrame("Swing on RISC OS 3");
        f.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        f.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                log("SWING DEMO3 OK (closed)");
                System.exit(0);
            }
        });
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 200; i++) sb.append("Line ").append(i).append(": the quick brown fox jumps over the lazy dog\n");
        JTextArea text = new JTextArea(sb.toString()) {
            @Override protected void paintComponent(java.awt.Graphics g) { paints++; super.paintComponent(g); }
        };
        JScrollPane sp = new JScrollPane(text);
        sp.addMouseWheelListener(e -> log("wheel rotation " + e.getWheelRotation() + " -> top line at y " + sp.getViewport().getViewPosition().y));
        JLabel size = new JLabel(" ");
        f.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                size.setText("Size " + f.getWidth() + " x " + f.getHeight());
                log("resized " + f.getWidth() + "x" + f.getHeight());
            }
            @Override public void componentMoved(ComponentEvent e) { log("moved " + f.getX() + "," + f.getY()); }
        });
        f.getContentPane().add(size, BorderLayout.NORTH);
        f.getContentPane().add(sp, BorderLayout.CENTER);
        f.setSize(460, 300);
        f.setLocation(300, 200);
        f.setVisible(true);
        log("frame shown " + f.getBounds());
    }
}
