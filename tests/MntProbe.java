import java.nio.file.*;
public class MntProbe {
    public static void main(String[] a) throws Exception {
        Path p = Paths.get(a[0]);
        Path r = p.toRealPath();
        System.out.println("arg      [" + p + "]");
        System.out.println("realpath [" + r + "]");
        for (Path q = r; q != null; q = q.getParent())
            System.out.println("  [" + q + "] dev=" + Files.getAttribute(q, "unix:dev") + " ino=" + Files.getAttribute(q, "unix:ino"));
    }
}
