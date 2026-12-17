import java.awt.*;
import java.awt.geom.*;
import java.awt.print.*;
import javax.print.*;

/** Printing on RISC OS: list the print services and the default page; "print" prints one test page. */
public class PrintTest implements Printable {
    public static void main(String[] a) throws Exception {
        PrintService[] all = PrintServiceLookup.lookupPrintServices(null, null);
        System.out.println("services " + all.length);
        for (PrintService s : all) System.out.println("  " + s.getName() + " flavors " + s.getSupportedDocFlavors().length);
        PrintService def = PrintServiceLookup.lookupDefaultPrintService();
        System.out.println("default " + (def == null ? "none" : def.getName()));
        PrinterJob job = PrinterJob.getPrinterJob();
        System.out.println("job " + job.getClass().getName());
        PageFormat pf = job.defaultPage();
        Paper p = pf.getPaper();
        System.out.printf("paper %.1f x %.1f pt, imageable %.1f,%.1f %.1f x %.1f%n",
            p.getWidth(), p.getHeight(), p.getImageableX(), p.getImageableY(), p.getImageableWidth(), p.getImageableHeight());
        javax.swing.JFrame frame = null;
        if (a.length > 1 && a[1].equals("gui")) {
            // as a desktop program prints: a window up (a Wimp task) first
            frame = new javax.swing.JFrame("Print test");
            frame.add(new javax.swing.JLabel("  Printing a test page...  "));
            frame.pack();
            frame.setVisible(true);
            Thread.sleep(2000);
        }
        if (a.length > 0 && a[0].equals("print")) {
            job.setJobName("OpenJDK print test");
            job.setPrintable(new PrintTest(), pf);
            long t = System.currentTimeMillis();
            job.print();
            System.out.println("printed in " + (System.currentTimeMillis() - t) + " ms");
        }
        System.exit(0);
    }

    public int print(Graphics g0, PageFormat pf, int page) {
        if (page > 0) return NO_SUCH_PAGE;
        Graphics2D g = (Graphics2D) g0;
        g.translate(pf.getImageableX(), pf.getImageableY());
        double w = pf.getImageableWidth(), h = pf.getImageableHeight();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.BLACK);
        g.draw(new Rectangle2D.Double(0.5, 0.5, w - 1, h - 1));
        g.setFont(new Font("Serif", Font.BOLD, 28));
        g.drawString("OpenJDK for RISC OS", 36, 60);
        g.setFont(new Font("SansSerif", Font.PLAIN, 12));
        g.drawString("A test page printed through the RISC OS printer driver (java.awt.print).", 36, 90);
        g.drawString("Paper " + Math.round(pf.getWidth()) + " x " + Math.round(pf.getHeight()) + " points.", 36, 108);
        Color[] c = { Color.RED, Color.ORANGE, Color.YELLOW, Color.GREEN, Color.BLUE, Color.MAGENTA };
        for (int i = 0; i < c.length; i++) {
            g.setColor(c[i]);
            g.fill(new Ellipse2D.Double(36 + i * 70, 140, 60, 60));
        }
        g.setPaint(new GradientPaint(36, 230, Color.WHITE, (float) (w - 36), 230, Color.DARK_GRAY));
        g.fill(new Rectangle2D.Double(36, 230, w - 72, 40));
        return PAGE_EXISTS;
    }
}
