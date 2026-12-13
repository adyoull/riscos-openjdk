// Copyright (c) 2026, Andrew Youll. Licensed as OpenJDK: GPLv2 with the Classpath Exception.
// FileScrollDemo: java.awt.ScrollPane and java.awt.FileDialog (load and save) on RISC OS.
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;

public class FileScrollDemo {
    public static void main(String[] a) throws Exception {
        int secs = a.length > 0 ? Integer.parseInt(a[0]) : 180;
        Frame f = new Frame("ScrollPane and FileDialog");
        Canvas grid = new Canvas() {
            @Override public void paint(Graphics g) {
                for (int y = 0; y < 20; y++) for (int x = 0; x < 20; x++) {
                    g.setColor((x + y) % 2 == 0 ? new Color(200, 220, 255) : Color.WHITE);
                    g.fillRect(x * 50, y * 50, 50, 50);
                    g.setColor(Color.BLACK);
                    g.drawString(x + "," + y, x * 50 + 10, y * 50 + 30);
                }
            }
        };
        grid.setPreferredSize(new Dimension(1000, 1000));
        grid.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                System.out.println("grid press " + (e.getX() / 50) + "," + (e.getY() / 50));
            }
        });
        ScrollPane sp = new ScrollPane(ScrollPane.SCROLLBARS_AS_NEEDED);
        sp.add(grid);
        sp.setSize(400, 260);
        sp.getHAdjustable().setUnitIncrement(25);
        sp.getVAdjustable().setUnitIncrement(25);
        sp.getHAdjustable().addAdjustmentListener(e -> System.out.println("scroll x " + e.getValue()));
        sp.getVAdjustable().addAdjustmentListener(e -> System.out.println("scroll y " + e.getValue()));
        Panel buttons = new Panel(new FlowLayout(FlowLayout.LEFT));
        Button open = new Button("Open..."), save = new Button("Save...");
        Label status = new Label("Choose a file", Label.LEFT);
        status.setPreferredSize(new Dimension(320, 20));
        buttons.add(open);
        buttons.add(save);
        buttons.add(status);
        open.addActionListener(e -> {
            FileDialog d = new FileDialog(f, "Open a file", FileDialog.LOAD);
            d.setVisible(true);
            System.out.println("open: dir " + d.getDirectory() + " file " + d.getFile());
            if (d.getFile() != null) {
                File file = new File(d.getDirectory(), d.getFile());
                status.setText(file.getName() + ": " + file.length() + " bytes");
            } else {
                status.setText("Open cancelled");
            }
        });
        save.addActionListener(e -> {
            FileDialog d = new FileDialog(f, "Save as", FileDialog.SAVE);
            d.setFile("JavaSaved");
            d.setVisible(true);
            System.out.println("save: dir " + d.getDirectory() + " file " + d.getFile());
            if (d.getFile() != null) {
                File file = new File(d.getDirectory(), d.getFile());
                try {
                    Files.writeString(file.toPath(), "Saved from Java on RISC OS\n");
                    status.setText("Saved " + file.getName());
                    System.out.println("wrote " + file + " " + file.length());
                } catch (IOException x) {
                    status.setText("Couldn't save: " + x.getMessage());
                    x.printStackTrace();
                }
            } else {
                status.setText("Save cancelled");
            }
        });
        f.add(sp, BorderLayout.CENTER);
        f.add(buttons, BorderLayout.SOUTH);
        f.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { System.exit(0); }
        });
        f.pack();
        f.setLocation(500, 150);
        f.setVisible(true);
        System.out.println("shown " + f.getSize() + " insets " + sp.getInsets() + " viewport " + sp.getViewportSize());
        Thread.sleep(secs * 1000L);
        System.out.println("timed out");
        System.exit(0);
    }
}
