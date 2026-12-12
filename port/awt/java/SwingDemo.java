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
 * M5 stage 2: Swing on OpenJDK's RISC OS AWT toolkit. A JFrame with a
 * label, buttons, a text field, a check box, a slider and a custom-painted
 * panel. Prints what happens; closes after the given seconds (default 60)
 * or when the window is closed.
 */
public class SwingDemo {
    public static void main(String[] args) throws Exception {
        int secs = args.length > 0 ? Integer.parseInt(args[0]) : 60;
        String dump = System.getProperty("swingdemo.dump");
        if (dump != null) {
            // every 10 s: all threads' stacks to the file (opened and closed
            // each time, so it can be read while the program runs)
            Thread wd = new Thread(() -> {
                for (int n = 1; ; n++) {
                    try { Thread.sleep(10000); } catch (InterruptedException e) { return; }
                    StringBuilder sb = new StringBuilder("dump " + n + " at " + (n * 10) + " s\n");
                    for (var e : Thread.getAllStackTraces().entrySet()) {
                        Thread t = e.getKey();
                        sb.append("\"").append(t.getName()).append("\" ").append(t.getState()).append('\n');
                        for (StackTraceElement el : e.getValue()) sb.append("    at ").append(el).append('\n');
                    }
                    try (java.io.FileWriter w = new java.io.FileWriter(dump, false)) {
                        w.write(sb.toString());
                    } catch (java.io.IOException ex) { }
                }
            }, "watchdog");
            wd.setDaemon(true);
            wd.start();
        }
        System.out.println("toolkit " + Toolkit.getDefaultToolkit().getClass().getName()
                           + ", headless " + GraphicsEnvironment.isHeadless()
                           + ", screen " + Toolkit.getDefaultToolkit().getScreenSize());
        SwingUtilities.invokeAndWait(SwingDemo::build);
        Thread.sleep(secs * 1000L);
        System.out.println("SWING DEMO OK (timeout)");
        System.exit(0);
    }

    static int clicks;

    static void build() {
        JFrame f = new JFrame("Swing on RISC OS");
        f.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        f.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                System.out.println("windowClosing");
                System.out.println("SWING DEMO OK (closed)");
                System.exit(0);
            }
            @Override public void windowGainedFocus(WindowEvent e) { System.out.println("focus gained"); }
            @Override public void windowOpened(WindowEvent e) { System.out.println("opened"); }
        });
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        JLabel label = new JLabel("Clicks: 0");
        JButton button = new JButton("Click me");
        button.addActionListener(e -> {
            clicks++;
            label.setText("Clicks: " + clicks);
            System.out.println("button pressed " + clicks);
        });
        JTextField text = new JTextField("Type here", 14);
        text.addActionListener(e -> System.out.println("text: " + text.getText()));
        JCheckBox check = new JCheckBox("Check");
        check.addActionListener(e -> System.out.println("check " + check.isSelected()));
        top.add(button);
        top.add(label);
        top.add(text);
        top.add(check);

        JSlider slider = new JSlider(0, 100, 30);
        slider.addChangeListener(e -> {
            if (!slider.getValueIsAdjusting()) System.out.println("slider " + slider.getValue());
        });

        JPanel canvas = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                g2.setPaint(new GradientPaint(0, 0, new Color(250, 250, 255), 0, h, new Color(200, 215, 240)));
                g2.fillRect(0, 0, w, h);
                int v = slider.getValue();
                g2.setColor(new Color(200, 40, 40));
                g2.fillOval(20, 20, 40 + v, 40 + v);
                g2.setColor(new Color(30, 60, 160));
                g2.setFont(new Font("Serif", Font.BOLD, 22));
                g2.drawString("Swing on the RISC OS Wimp", 180, 50);
                g2.setFont(new Font("SansSerif", Font.PLAIN, 14));
                g2.drawString("Slider: " + v + "   Clicks: " + clicks, 180, 80);
            }
        };
        canvas.setPreferredSize(new Dimension(520, 200));
        slider.addChangeListener(e -> canvas.repaint());
        button.addActionListener(e -> canvas.repaint());

        f.getContentPane().add(top, BorderLayout.NORTH);
        f.getContentPane().add(canvas, BorderLayout.CENTER);
        f.getContentPane().add(slider, BorderLayout.SOUTH);
        f.pack();
        f.setLocation(300, 200);
        f.setVisible(true);
        System.out.println("frame shown " + f.getBounds());
    }
}
