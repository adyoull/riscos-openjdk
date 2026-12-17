import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import javax.swing.*;

/**
 * OpenJDK for RISC OS performance set. "cpu": CPU kernels (best of 5 runs,
 * after warm-up), "repaint": Swing full-window repaints per second,
 * "start": time from JVM start to a window on screen. One line per result:
 * "PERF name value unit".
 */
public class Perf {
    static void out(String name, double v, String unit) {
        System.out.printf(Locale.ROOT, "PERF %s %.1f %s%n", name, v, unit);
    }

    interface K { long run(); }

    static void kernel(String name, K k) {
        long best = Long.MAX_VALUE, sink = 0;
        for (int i = 0; i < 7; i++) {
            long t = System.nanoTime();
            sink += k.run();
            long d = System.nanoTime() - t;
            if (i >= 2) best = Math.min(best, d);      // two warm-up runs
        }
        out(name, best / 1e6, "ms");
        if (sink == 42) System.out.print("");
    }

    static int fib(int n) { return n < 2 ? n : fib(n - 1) + fib(n - 2); }

    static volatile long sinkv;

    /** Millions of loop rounds in ms milliseconds, on this thread. */
    static double busy(long ms, Object unused) {
        long end = System.nanoTime() + ms * 1_000_000L, n = 0, x = 1;
        while (System.nanoTime() < end) {
            for (int i = 0; i < 10000; i++) x = x * 6364136223846793005L + 1442695040888963407L;
            n += 10000;
        }
        sinkv = x;
        return n / 1e6;
    }

    static long par(int jobs) throws Exception {
        Thread[] t = new Thread[jobs];
        final int[] o = new int[jobs];
        long t0 = System.nanoTime();
        for (int i = 0; i < jobs; i++) {
            final int k = i;
            t[i] = new Thread(() -> { int s = 0; for (int r = 0; r < 16 / jobs; r++) s += fib(30); o[k] = s; }, "par" + i);
            t[i].start();
        }
        for (Thread x : t) x.join();
        sinkv += o[0];
        return (System.nanoTime() - t0) / 1000000;
    }

    public static void main(String[] a) throws Exception {
        long jvmStart = java.lang.management.ManagementFactory.getRuntimeMXBean().getStartTime();
        String mode = a.length > 0 ? a[0] : "cpu";
        if (mode.equals("cpu")) {
            kernel("fib27", () -> fib(27));
            kernel("hashmap200k", () -> {
                HashMap<Integer, Integer> m = new HashMap<>();
                for (int i = 0; i < 200000; i++) m.merge(i % 1000, i / 7, Integer::sum);
                return m.size();
            });
            kernel("sort300k", () -> {
                Random r = new Random(1);
                int[] x = new int[300000];
                for (int i = 0; i < x.length; i++) x[i] = r.nextInt();
                Arrays.sort(x);
                return x[0];
            });
            kernel("strings100k", () -> {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < 100000; i++) { sb.append(i).append(','); if (sb.length() > 10000) sb.setLength(0); }
                return sb.length();
            });
            kernel("mandel200", () -> {
                long n = 0;
                for (int y = 0; y < 200; y++) for (int x = 0; x < 200; x++) {
                    double cr = x / 100.0 - 1.5, ci = y / 100.0 - 1.0, zr = 0, zi = 0; int k = 0;
                    while (k < 64 && zr * zr + zi * zi < 4) { double t = zr * zr - zi * zi + cr; zi = 2 * zr * zi + ci; zr = t; k++; }
                    n += k;
                }
                return n;
            });
            kernel("alloc1m", () -> {
                long s = 0;
                for (int i = 0; i < 1000000; i++) { int[] b = new int[4]; b[1] = i; s += b[1]; }
                return s;
            });
            kernel("regex20k", () -> {
                java.util.regex.Pattern p = java.util.regex.Pattern.compile("([a-z]+)@([a-z]+)\\.org");
                long c = 0;
                for (int i = 0; i < 20000; i++) if (p.matcher("mail user" + (i % 10) + " name@riscos.org now").find()) c++;
                return c;
            });
        } else if (mode.equals("par")) {
            // 16 x fib(30) over 1, 2 and 4 threads: what extra cores give
            for (int warm = 0; warm < 2; warm++) par(4);
            for (int jobs : new int[] {1, 2, 4}) {
                long best = Long.MAX_VALUE;
                for (int r = 0; r < 3; r++) best = Math.min(best, par(jobs));
                out("par16xfib30_" + jobs + "t", best, "ms");
            }
        } else if (mode.equals("overhead")) {
            // how much CPU a window's small updates leave for other work: a
            // busy thread counts for 6 s, first alone, then while a 200x20
            // area of a window changes 25 times a second (as a clock or a
            // progress line does), each change copied to the screen
            JLabel l = new JLabel("0");
            l.setFont(new Font("SansSerif", Font.PLAIN, 16));
            JPanel p = new JPanel(new BorderLayout());
            p.setPreferredSize(new Dimension(640, 480));
            p.add(l, BorderLayout.NORTH);
            JFrame f = new JFrame("Perf overhead");
            SwingUtilities.invokeAndWait(() -> { f.add(p); f.pack(); f.setLocation(100, 100); f.setVisible(true); });
            Thread.sleep(3000);
            busy(4000, null);                                  // (compiled by now)
            out("busy_alone", busy(6000, null), "Mloops");
            int[] n = { 0 };
            javax.swing.Timer t = new javax.swing.Timer(40, e -> l.setText("update " + (++n[0]) + "  " + System.nanoTime()));
            t.start();
            out("busy_with_updates", busy(6000, null), "Mloops");
            t.stop();
            out("updates", n[0], "count");
            Thread.sleep(500);
            out("busy_alone_again", busy(6000, null), "Mloops");
            System.exit(0);
        } else if (mode.equals("repaint") || mode.equals("start")) {
            final int W = 640, H = 480;
            JPanel p = new JPanel() {
                int n;
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0;
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setPaint(new GradientPaint(0, 0, new Color(40, 60, 120), W, H, new Color(200, 220, 255)));
                    g.fillRect(0, 0, getWidth(), getHeight());
                    for (int i = 0; i < 20; i++) {
                        g.setColor(new Color((i * 37 + n) & 255, (i * 91) & 255, 200));
                        g.fillOval((i * 31 + n * 3) % W, (i * 17) % H, 60, 40);
                    }
                    g.setColor(Color.BLACK);
                    g.setFont(new Font("SansSerif", Font.PLAIN, 14));
                    for (int i = 0; i < 12; i++) g.drawString("Repaint test line " + i + " frame " + n, 20, 30 + i * 18);
                    n++;
                }
            };
            p.setPreferredSize(new Dimension(W, H));
            JFrame f = new JFrame("Perf");
            SwingUtilities.invokeAndWait(() -> {
                f.add(p);
                f.pack();
                f.setLocation(100, 100);
                f.setVisible(true);
            });
            while (!p.isShowing()) Thread.sleep(10);
            SwingUtilities.invokeAndWait(() -> {});
            out("window_up", System.currentTimeMillis() - jvmStart, "ms");
            if (mode.equals("repaint")) {
                Thread.sleep(1000);
                for (int pass = 0; pass < 2; pass++) {
                    int frames = 100;
                    long t = System.nanoTime();
                    for (int i = 0; i < frames; i++) {
                        SwingUtilities.invokeAndWait(() -> p.paintImmediately(0, 0, W, H));
                    }
                    Toolkit.getDefaultToolkit().sync();
                    double s = (System.nanoTime() - t) / 1e9;
                    out("repaint640x480_pass" + pass, frames / s, "fps");
                }
                // a small region (as typing or a status line does)
                int frames = 300;
                long t = System.nanoTime();
                for (int i = 0; i < frames; i++) SwingUtilities.invokeAndWait(() -> p.paintImmediately(20, 20, 200, 20));
                out("repaint200x20", frames / ((System.nanoTime() - t) / 1e9), "fps");
            }
            System.exit(0);
        }
        System.exit(0);
    }
}
