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
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.UIManager;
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
        JPanel south = new JPanel(new BorderLayout());
        south.add(new JTextField("A field: not in a pane"), BorderLayout.CENTER);
        JPanel opts = new JPanel();
        JCheckBox cb = new JCheckBox("Option", true);
        JCheckBox cb2 = new JCheckBox("Off");
        JRadioButton r1 = new JRadioButton("One", true), r2 = new JRadioButton("Two");
        ButtonGroup g = new ButtonGroup();
        g.add(r1);
        g.add(r2);
        JButton btn = new JButton("Button");
        btn.addActionListener(e -> log("button"));
        cb.addActionListener(e -> log("option " + cb.isSelected()));
        r2.addActionListener(e -> log("radio two"));
        opts.add(cb);
        opts.add(cb2);
        opts.add(r1);
        opts.add(r2);
        opts.add(btn);
        south.add(opts, BorderLayout.SOUTH);
        f.getContentPane().add(south, BorderLayout.SOUTH);
        f.setBounds(300, 200, 600, 400);
        f.setVisible(true);
        log("frame shown, look and feel " + UIManager.getLookAndFeel().getName());
    }
}
