import java.awt.Desktop;
import java.io.File;
import java.net.URI;

/** java.awt.Desktop on RISC OS: what's supported, then open a directory and browse URIs. */
public class DesktopTest {
    public static void main(String[] a) throws Exception {
        System.out.println("isDesktopSupported " + Desktop.isDesktopSupported());
        Desktop d = Desktop.getDesktop();
        for (Desktop.Action x : Desktop.Action.values())
            if (d.isSupported(x)) System.out.println("supported " + x);
        for (String s : a) {
            try {
                if (s.startsWith("open:")) { d.open(new File(s.substring(5))); System.out.println("opened " + s); }
                else if (s.startsWith("mail:")) { d.mail(new URI(s.substring(5))); System.out.println("mailed " + s); }
                else { d.browse(new URI(s)); System.out.println("browsed " + s); }
            } catch (Exception e) {
                System.out.println("failed " + s + ": " + e);
            }
        }
        Thread.sleep(3000);
        System.out.println("done");
        System.exit(0);
    }
}
