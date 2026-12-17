import com.sun.jna.*;
import com.sun.jna.ptr.*;

/** JNA on RISC OS: load the dispatch library, call C functions in the process, a callback, memory. */
public class JnaTest {
    public interface Compare extends Callback { int invoke(Pointer a, Pointer b); }

    public static void main(String[] a) throws Exception {
        System.out.println("jna " + Native.VERSION + " native " + Native.VERSION_NATIVE + " prefix " + Platform.RESOURCE_PREFIX);
        NativeLibrary p = NativeLibrary.getProcess();
        Function strlen = p.getFunction("strlen");
        System.out.println("strlen(\"RISC OS\") = " + strlen.invokeInt(new Object[] { "RISC OS" }));
        Function getpid = p.getFunction("getpid");
        System.out.println("getpid() = " + getpid.invokeInt(new Object[0]));
        Function snprintf = p.getFunction("snprintf");
        Memory buf = new Memory(64);
        snprintf.invokeInt(new Object[] { buf, 64, "%s %d %.2f", "JNA", 42, 3.14159 });
        System.out.println("snprintf -> " + buf.getString(0));
        // a callback: qsort an int array
        Memory arr = new Memory(5 * 4);
        int[] v = { 5, 3, 9, 1, 7 };
        arr.write(0, v, 0, 5);
        Compare cmp = (x, y) -> Integer.compare(x.getInt(0), y.getInt(0));
        p.getFunction("qsort").invokeVoid(new Object[] { arr, 5, 4, cmp });
        int[] out = arr.getIntArray(0, 5);
        System.out.println("qsort with a Java callback -> " + java.util.Arrays.toString(out));
        System.out.println("JNA OK");
    }
}
