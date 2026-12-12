// Copyright (c) 2026, Andrew Youll. Licensed as OpenJDK: GPLv2 with the Classpath Exception.
// AwtDemo: AWT's own components (no Swing) on RISC OS. Prints what happens; quits after N seconds.
import java.awt.*;
import java.awt.event.*;

public class AwtDemo {
    public static void main(String[] a) throws Exception {
        int secs = a.length > 0 ? Integer.parseInt(a[0]) : 120;
        Frame f = new Frame("AWT demo");
        f.setLayout(new BorderLayout(4, 4));
        Panel top = new Panel(new FlowLayout(FlowLayout.LEFT));
        top.add(new Label("Name:"));
        TextField tf = new TextField("Type here", 16);
        top.add(tf);
        Button b = new Button("Press me");
        top.add(b);
        Choice ch = new Choice();
        for (String s : new String[] { "Red", "Green", "Blue" }) ch.add(s);
        top.add(ch);
        f.add(top, BorderLayout.NORTH);
        TextArea ta = new TextArea("A TextArea.\nLine 2\nLine 3\n", 6, 30);
        f.add(ta, BorderLayout.CENTER);
        List li = new List(6, false);
        for (int i = 1; i <= 12; i++) li.add("Item " + i);
        f.add(li, BorderLayout.EAST);
        Panel bottom = new Panel(new FlowLayout(FlowLayout.LEFT));
        Checkbox c1 = new Checkbox("Option", true);
        CheckboxGroup g = new CheckboxGroup();
        Checkbox r1 = new Checkbox("One", g, true), r2 = new Checkbox("Two", g, false);
        bottom.add(c1); bottom.add(r1); bottom.add(r2);
        Scrollbar sb = new Scrollbar(Scrollbar.HORIZONTAL, 20, 10, 0, 100);
        sb.setPreferredSize(new Dimension(160, 20));
        bottom.add(sb);
        Canvas cv = new Canvas() {
            int n;
            @Override public void paint(Graphics gr) {
                gr.setColor(new Color(30, 90, 180));
                gr.fillOval(4, 4, getWidth() - 8, getHeight() - 8);
                gr.setColor(Color.WHITE);
                gr.drawString("Canvas " + n, 14, getHeight() / 2 + 4);
            }
            { addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { n++; System.out.println("canvas press " + e.getPoint()); repaint(); }
              }); }
        };
        cv.setPreferredSize(new Dimension(90, 40));
        bottom.add(cv);
        f.add(bottom, BorderLayout.SOUTH);
        b.addActionListener(e -> { System.out.println("button: " + tf.getText()); ta.append("Button pressed\n"); });
        tf.addActionListener(e -> System.out.println("textfield action: " + e.getActionCommand()));
        tf.addTextListener(e -> System.out.println("text now: " + tf.getText()));
        ch.addItemListener(e -> System.out.println("choice: " + ch.getSelectedItem()));
        li.addItemListener(e -> System.out.println("list: " + li.getSelectedItem()));
        li.addActionListener(e -> System.out.println("list action: " + e.getActionCommand()));
        c1.addItemListener(e -> System.out.println("option: " + c1.getState()));
        r1.addItemListener(e -> System.out.println("radio: " + g.getSelectedCheckbox().getLabel()));
        r2.addItemListener(e -> System.out.println("radio: " + g.getSelectedCheckbox().getLabel()));
        sb.addAdjustmentListener(e -> System.out.println("scrollbar: " + e.getValue()));
        // a MenuBar (Menu over the window opens it) and a PopupMenu (Menu over the TextArea)
        MenuBar mb = new MenuBar();
        Menu file = new Menu("File");
        MenuItem clear = new MenuItem("Clear text");
        clear.addActionListener(e -> { System.out.println("menu: clear"); ta.setText(""); });
        file.add(clear);
        file.addSeparator();
        MenuItem quit = new MenuItem("Quit");
        quit.addActionListener(e -> { System.out.println("menu: quit"); System.exit(0); });
        file.add(quit);
        Menu view = new Menu("View");
        CheckboxMenuItem big = new CheckboxMenuItem("Big text", false);
        big.addItemListener(e -> { System.out.println("menu: big " + big.getState());
            ta.setFont(new Font("Dialog", Font.PLAIN, big.getState() ? 20 : 12)); });
        view.add(big);
        Menu colour = new Menu("Colour");
        for (String s : new String[] { "Red", "Blue" }) {
            MenuItem mi = new MenuItem(s);
            mi.addActionListener(e -> { System.out.println("menu: colour " + s);
                ta.setForeground(s.equals("Red") ? Color.RED : Color.BLUE); });
            colour.add(mi);
        }
        view.add(colour);
        mb.add(file);
        mb.add(view);
        f.setMenuBar(mb);
        PopupMenu pop = new PopupMenu("Text");
        MenuItem hello = new MenuItem("Say hello");
        hello.addActionListener(e -> { System.out.println("popup: hello"); ta.append("Hello\n"); });
        pop.add(hello);
        ta.add(pop);
        ta.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { if (e.isPopupTrigger()) pop.show(ta, e.getX(), e.getY()); }
        });
        f.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { System.out.println("closing"); System.exit(0); }
        });
        f.pack();
        f.setLocation(400, 200);
        f.setVisible(true);
        System.out.println("shown " + f.getSize());
        Thread.sleep(secs * 1000L);
        System.out.println("timed out");
        System.exit(0);
    }
}
