// Copyright (c) 2026, Andrew Youll. Licensed as OpenJDK: GPLv2 with the Classpath Exception.
// TrayDemo: a java.awt.TrayIcon on the RISC OS icon bar (Select: its action;
// Menu: its PopupMenu). Prints what happens; quits by itself after N seconds.
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;

public class TrayDemo {
    public static void main(String[] a) throws Exception {
        int secs = a.length > 0 ? Integer.parseInt(a[0]) : 120;
        System.out.println("tray supported " + SystemTray.isSupported());
        SystemTray tray = SystemTray.getSystemTray();
        System.out.println("tray icon size " + tray.getTrayIconSize());
        BufferedImage im = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(200, 30, 30));
        g.fillOval(1, 1, 14, 14);
        g.setColor(Color.WHITE);
        g.fillRect(7, 3, 2, 7);
        g.fillRect(7, 11, 2, 2);
        g.dispose();
        // Swing inside the window: AWT's own widgets (Label, Button...) have no RISC OS peers yet
        javax.swing.JFrame f = new javax.swing.JFrame("Tray demo");
        javax.swing.JLabel l = new javax.swing.JLabel("Click the red icon on the icon bar", javax.swing.SwingConstants.CENTER);
        f.setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        f.add(l);
        f.setSize(360, 120);
        f.setLocation(500, 300);
        PopupMenu pm = new PopupMenu();
        MenuItem show = new MenuItem("Show window");
        CheckboxMenuItem tick = new CheckboxMenuItem("Ticked", true);
        MenuItem grey = new MenuItem("Greyed");
        grey.setEnabled(false);
        MenuItem quit = new MenuItem("Quit");
        pm.add(show);
        pm.add(tick);
        pm.add(grey);
        pm.addSeparator();
        pm.add(quit);
        TrayIcon ti = new TrayIcon(im, "Tray demo", pm);
        ti.setImageAutoSize(true);
        ti.addActionListener(e -> {
            System.out.println("action " + e.getActionCommand());
            l.setText("Select on the icon at " + new java.util.Date());
            f.setVisible(true);
            f.toFront();
        });
        show.addActionListener(e -> { System.out.println("menu: show"); f.setVisible(true); f.toFront(); });
        tick.addItemListener(e -> System.out.println("menu: ticked " + tick.getState()));
        quit.addActionListener(e -> { System.out.println("menu: quit"); System.exit(0); });
        f.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) { f.setVisible(false); System.out.println("window hidden"); }
        });
        tray.add(ti);
        System.out.println("added icon");
        f.setVisible(true);
        Thread.sleep(secs * 1000L);
        System.out.println("timed out");
        System.exit(0);
    }
}
