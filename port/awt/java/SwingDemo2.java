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
 * M5 stage 2, more of Swing on the RISC OS toolkit: a menu bar, a modal
 * dialog (JOptionPane), a popup menu on the Menu button, double clicks, a
 * second window and the close icon. Prints what happens; exits when the
 * main window is closed, Quit is chosen, or after the given seconds
 * (default 120).
 */
public class SwingDemo2 {
    static void log(String s) {
        System.out.println(s);
        System.out.flush();
    }

    public static void main(String[] args) throws Exception {
        int secs = args.length > 0 ? Integer.parseInt(args[0]) : 120;
        SwingUtilities.invokeAndWait(SwingDemo2::build);
        Thread.sleep(secs * 1000L);
        log("SWING DEMO2 OK (timeout)");
        System.exit(0);
    }

    static void build() {
        JFrame f = new JFrame("Swing on RISC OS 2");
        f.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        f.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                log("windowClosing main");
                f.dispose();
                log("SWING DEMO2 OK (closed)");
                System.exit(0);
            }
        });

        JMenuBar mb = new JMenuBar();
        JMenu file = new JMenu("File");
        JMenuItem dlg = new JMenuItem("Message dialog...");
        dlg.addActionListener(e -> {
            log("menu: dialog");
            JOptionPane.showMessageDialog(f, "A modal dialog on RISC OS", "Dialog", JOptionPane.INFORMATION_MESSAGE);
            log("dialog closed");
        });
        JMenuItem win = new JMenuItem("Second window");
        win.addActionListener(e -> secondWindow());
        JMenuItem quit = new JMenuItem("Quit");
        quit.addActionListener(e -> { log("menu: quit"); log("SWING DEMO2 OK (quit)"); System.exit(0); });
        file.add(dlg);
        file.add(win);
        file.addSeparator();
        file.add(quit);
        mb.add(file);
        f.setJMenuBar(mb);

        JLabel status = new JLabel("Double-click or Menu-click the area below");
        JPopupMenu popup = new JPopupMenu();
        for (String s : new String[] { "Red", "Green", "Blue" }) {
            JMenuItem it = new JMenuItem(s);
            it.addActionListener(e -> { log("popup: " + s); status.setText("Popup chose " + s); });
            popup.add(it);
        }
        JPanel area = new JPanel();
        area.setBackground(new Color(225, 235, 250));
        area.setPreferredSize(new Dimension(420, 220));
        area.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { maybePopup(e); }
            @Override public void mouseReleased(MouseEvent e) { maybePopup(e); }
            @Override public void mouseClicked(MouseEvent e) {
                log("clicked button " + e.getButton() + " count " + e.getClickCount() + " at " + e.getX() + "," + e.getY());
                if (e.getClickCount() == 2) status.setText("Double click at " + e.getX() + "," + e.getY());
            }
            void maybePopup(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    log("popup trigger at " + e.getX() + "," + e.getY());
                    popup.show(area, e.getX(), e.getY());
                }
            }
        });
        f.getContentPane().add(status, BorderLayout.NORTH);
        f.getContentPane().add(area, BorderLayout.CENTER);
        f.pack();
        f.setLocation(300, 200);
        f.setVisible(true);
        log("frame shown " + f.getBounds());
    }

    static void secondWindow() {
        log("menu: second window");
        JFrame g = new JFrame("Second window");
        g.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        g.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) { log("second window closed"); }
        });
        JButton b = new JButton("Close me");
        b.addActionListener(e -> g.dispose());
        g.getContentPane().add(b);
        g.setSize(240, 120);
        g.setLocation(800, 260);
        g.setVisible(true);
    }
}
