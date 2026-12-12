/*
 * Copyright (c) 2026, Andrew Youll. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.
 */

import java.awt.BorderLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * M5 test: two scroll panes in one window. The Wimp scroll bars follow the
 * pane under the pointer, else the one with the keyboard focus.
 * Argument: seconds before it exits by itself (default 90).
 */
public class SwingDemo4 {
    static void log(String s) { System.out.println(s); System.out.flush(); }

    public static void main(String[] args) throws Exception {
        int secs = args.length > 0 ? Integer.parseInt(args[0]) : 90;
        SwingUtilities.invokeAndWait(SwingDemo4::build);
        Thread.sleep(secs * 1000L);
        log("SWING DEMO4 OK (timeout)");
        System.exit(0);
    }

    static void build() {
        JFrame f = new JFrame("Two panes");
        f.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        f.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                log("SWING DEMO4 OK (closed)");
                System.exit(0);
            }
        });
        StringBuilder a = new StringBuilder();
        for (int i = 1; i <= 200; i++) a.append("Left ").append(i).append('\n');
        StringBuilder b = new StringBuilder();
        for (int i = 1; i <= 120; i++) {
            b.append("Right ").append(i).append(": a much longer line, so that this pane scrolls sideways as well as down\n");
        }
        JScrollPane left = new JScrollPane(new JTextArea(a.toString()));
        JScrollPane right = new JScrollPane(new JTextArea(b.toString()));
        left.getViewport().addChangeListener(e -> log("left at " + left.getViewport().getViewPosition()));
        right.getViewport().addChangeListener(e -> log("right at " + right.getViewport().getViewPosition()));
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setDividerLocation(180);
        f.getContentPane().add(split, BorderLayout.CENTER);
        f.getContentPane().add(new JTextField("A field: not in a pane"), BorderLayout.SOUTH);
        f.setBounds(300, 200, 600, 400);
        f.setVisible(true);
        log("frame shown");
    }
}
