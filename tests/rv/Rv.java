import java.lang.invoke.*;
import java.nio.file.*;
public class Rv {
  static int callN(RvI i) { return i.n(); }
  static int mh(MethodHandle h, String s) throws Throwable { return (int) h.invokeExact(s); }
  public static void main(String[] a) throws Throwable {
    MethodHandle h = MethodHandles.lookup().findVirtual(String.class, "length", MethodType.methodType(int.class));
    int npe = 0, ame = 0;
    for (int i = 0; i < 20000; i++) {
      try { mh(h, (i % 100 == 99) ? null : "abc"); } catch (NullPointerException e) { npe++; }
    }
    System.out.println("MH null receiver NPEs: " + npe + " (want 200)");
    RvI c = new RvC();
    for (int i = 0; i < 20000; i++) {
      try { callN(c); } catch (AbstractMethodError e) { ame++; }
    }
    System.out.println("itable AME: " + ame + " (want 20000)");
    int n = 0;
    for (FileStore fs : FileSystems.getDefault().getFileStores()) { n++; System.out.println("store " + fs.name() + " " + fs.type()); }
    System.out.println("file stores: " + n);
    FileStore s = Files.getFileStore(Paths.get(a.length > 0 ? a[0] : "."));
    System.out.println("FileStore of " + (a.length > 0 ? a[0] : ".") + ": " + s.name() + " total=" + s.getTotalSpace() + " usable=" + s.getUsableSpace());
    System.out.println("Rv ALL DONE");
  }
}
