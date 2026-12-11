import java.io.*;
public class Pb {
  static void run(String... cmd) {
    try {
      Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
      String out = new String(p.getInputStream().readAllBytes()).trim();
      System.out.println(String.join(" ", cmd) + ": started, exit " + p.waitFor() + ", output [" + out + "]");
    } catch (IOException e) {
      System.out.println(String.join(" ", cmd) + ": IOException (" + e.getMessage() + ")");
    } catch (InterruptedException e) { System.out.println("interrupted"); }
  }
  public static void main(String[] a) {
    run("nosuchcmd");                       // want IOException
    run("nosuchcmd", "x");                  // with arguments too
    run("Echo", "hello from Echo");         // a module command: want it to start
    run(a[0]);                              // the kid by full path: want exit 7
    ProcessBuilder pb = new ProcessBuilder("nosuchcmd");
    pb.environment().put("PBTEST", "1");    // the modified-environment path
    try { pb.start(); System.out.println("env: started (wrong)"); }
    catch (IOException e) { System.out.println("env: IOException (" + e.getMessage() + ")"); }
    System.out.println("PB DONE");
  }
}
