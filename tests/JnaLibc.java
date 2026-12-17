import com.sun.jna.*;

/** JNA as programs usually use it: an interface loaded from the C library ("c"). */
public class JnaLibc {
    public interface CLib extends Library {
        CLib INSTANCE = Native.load("c", CLib.class);
        int getpid();
        int abs(int x);
        long strlen(String s);
        String getenv(String name);
        int puts(String s);
    }

    public static void main(String[] a) {
        System.out.println("abs(-42) = " + CLib.INSTANCE.abs(-42));
        System.out.println("strlen = " + CLib.INSTANCE.strlen("OpenJDK on RISC OS"));
        System.out.println("getpid = " + CLib.INSTANCE.getpid());
        System.out.println("getenv(Wimp$ScrapDir) = " + CLib.INSTANCE.getenv("Wimp$ScrapDir"));
        System.out.println("JNA libc OK");
    }
}
