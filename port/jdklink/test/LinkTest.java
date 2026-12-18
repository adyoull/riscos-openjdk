/* A class for jdklinktest: fields, overloads and mixed arguments. */
public class LinkTest {
    public static int counter = 7;
    public double value;
    public String name = "start";
    public LinkTest(double v) { value = v; }
    public String mix(int i, long j, double d, float f, char c, short s, byte b, boolean z, String t) {
        return i + "," + j + "," + d + "," + f + "," + c + "," + s + "," + b + "," + z + "," + t;
    }
    public static long sum(long[] a) { long s = 0; for (long x : a) s += x; return s; }
    public static void boom(String why) { throw new IllegalStateException(why); }
    public double twice() { return value * 2; }
}
