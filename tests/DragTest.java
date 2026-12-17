import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.event.*;
import javax.swing.*;

/** Dragging out of Java: a label to drag text from, a field to drop on; runs for N seconds. */
public class DragTest {
    static volatile boolean started;
    public static void main(String[] a) throws Exception {
        int secs = a.length > 0 ? Integer.parseInt(a[0]) : 90;
        SwingUtilities.invokeAndWait(() -> {
            JFrame f = new JFrame("DragTest");
            JLabel src = new JLabel("  DRAG THIS TEXT  ");
            src.setOpaque(true);
            src.setBackground(Color.YELLOW);
            src.setFont(src.getFont().deriveFont(24f));
            src.setTransferHandler(new TransferHandler("text") {
                @Override public int getSourceActions(JComponent c) { return COPY; }
                @Override protected Transferable createTransferable(JComponent c) {
                    return new StringSelection("Hello from Java, dragged out at " + new java.util.Date());
                }
                @Override protected void exportDone(JComponent c, Transferable t, int action) {
                    System.out.println("exportDone action " + action);
                }
            });
            src.addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    System.out.println("pressed");
                    DragTest.started = false;
                }
            });
            src.addMouseMotionListener(new MouseMotionAdapter() {
                @Override public void mouseDragged(MouseEvent e) {
                    if (!DragTest.started) {
                        DragTest.started = true;
                        System.out.println("dragging: exportAsDrag");
                        src.getTransferHandler().exportAsDrag(src, e, TransferHandler.COPY);
                    }
                }
            });
            JTextField target = new JTextField("drop here", 30);
            target.setFont(target.getFont().deriveFont(20f));
            f.setLayout(new BorderLayout(10, 10));
            f.add(src, BorderLayout.NORTH);
            f.add(target, BorderLayout.SOUTH);
            f.pack();
            f.setLocation(200, 200);
            f.setVisible(true);
            Timer t = new Timer(1000, ev -> System.out.println("field: " + target.getText()));
            t.setRepeats(false);
            new Timer(5000, ev -> System.out.println("field now: " + target.getText())).start();
        });
        Thread.sleep(secs * 1000L);
        System.exit(0);
    }
}
