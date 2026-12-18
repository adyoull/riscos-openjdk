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
    /* a long call: counts the primes below n by trial division */
    public static int primes(int n) {
        int c = 0;
        for (int i = 2; i < n; i++) { boolean p = true; for (int d = 2; d * d <= i; d++) if (i % d == 0) { p = false; break; } if (p) c++; }
        return c;
    }
    public double twice() { return value * 2; }
}
