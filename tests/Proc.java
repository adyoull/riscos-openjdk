import java.io.*;
import java.util.*;
public class Proc {
    public static void main(String[] a) throws Exception {
        String kid = a[0];
        ProcessBuilder pb = new ProcessBuilder(kid, "one", "two words");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes()).trim();
        String err = new String(p.getErrorStream().readAllBytes()).trim();
        int rc = p.waitFor();
        System.out.println("stdout: " + out);
        System.out.println("stderr: " + err);
        System.out.println("exit: " + rc + " (expect 7)");
        Process q = new ProcessBuilder(kid, "merged").redirectErrorStream(true).start();
        String both = new String(q.getInputStream().readAllBytes()).trim().replace('\n', '|');
        System.out.println("merged: " + both + ", exit " + q.waitFor());
        boolean ok = out.equals("kid says hi: [one] [two words]") && err.equals("kid to stderr") && rc == 7;
        try { new ProcessBuilder(kid + "-missing").start(); System.out.println("missing: started?!"); ok = false; }
        catch (IOException e) { System.out.println("missing: IOException ok (" + e.getMessage() + ")"); }
        System.out.println(ok ? "PROC OK" : "PROC FAILED");
    }
}
