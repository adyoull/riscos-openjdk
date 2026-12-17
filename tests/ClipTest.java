import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.image.BufferedImage;
import javax.swing.*;

/** Clipboard pictures between two Java programs: "copy N" holds a picture for N s; "paste" reads it back. */
public class ClipTest {
    public static void main(String[] a) throws Exception {
        JFrame f = new JFrame("Clip " + a[0]);
        f.add(new JLabel("  clipboard test: " + a[0] + "  "));
        f.pack();
        f.setVisible(true);
        Clipboard cb = Toolkit.getDefaultToolkit().getSystemClipboard();
        if (a[0].equals("copy")) {
            BufferedImage img = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.setColor(Color.WHITE); g.fillRect(0, 0, 120, 80);
            g.setColor(Color.RED); g.fillRect(0, 0, 60, 40);
            g.setColor(Color.BLUE); g.fillOval(60, 40, 60, 40);
            g.dispose();
            Transferable t = new Transferable() {
                public DataFlavor[] getTransferDataFlavors() { return new DataFlavor[] { DataFlavor.imageFlavor }; }
                public boolean isDataFlavorSupported(DataFlavor fl) { return DataFlavor.imageFlavor.equals(fl); }
                public Object getTransferData(DataFlavor fl) { return img; }
            };
            SwingUtilities.invokeAndWait(() -> cb.setContents(t, null));
            System.out.println("copied 120x80");
            Thread.sleep(Integer.parseInt(a[1]) * 1000L);
        } else {
            Transferable t = cb.getContents(null);
            if (t == null) {
                System.out.println("paste: nothing");
            } else if (t.isDataFlavorSupported(DataFlavor.imageFlavor)) {
                Image img = (Image) t.getTransferData(DataFlavor.imageFlavor);
                BufferedImage bi = (BufferedImage) img;
                System.out.printf("paste: image %dx%d, (10,10)=%06x (100,70)=%06x (110,5)=%06x%n", bi.getWidth(), bi.getHeight(),
                    bi.getRGB(10, 10) & 0xFFFFFF, bi.getRGB(bi.getWidth() * 100 / 120, bi.getHeight() * 70 / 80) & 0xFFFFFF,
                    bi.getRGB(bi.getWidth() * 110 / 120, 5) & 0xFFFFFF);
            } else if (t.isDataFlavorSupported(DataFlavor.stringFlavor)) {
                System.out.println("paste: text " + t.getTransferData(DataFlavor.stringFlavor));
            } else {
                System.out.println("paste: other");
            }
        }
        System.exit(0);
    }
}
