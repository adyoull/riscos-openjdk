import java.lang.invoke.*;
interface NpeI { int m(); }
class NpeA implements NpeI { int f = 7; public int m() { return f; } int v() { return f + 1; } final int fin() { return f + 2; } }
public class Npe {
    static int getf(NpeA o)        { return o.f; }
    static void putf(NpeA o)       { o.f = 3; }
    static int alen(int[] a)    { return a.length; }
    static int aload(int[] a)   { return a[1]; }
    static void astore(int[] a) { a[1] = 9; }
    static void aastore(Object[] a) { a[0] = "s"; }
    static int virt(NpeA o)        { return o.v(); }
    static int iface(NpeI o)       { return o.m(); }
    static int fin(NpeA o)         { return o.fin(); }
    static int sync(Object o)   { synchronized (o) { return 1; } }
    static int mh(MethodHandle h) throws Throwable { return (int) h.invokeExact(); }
    static int thr(RuntimeException e) { throw e; }
    static final String[] NAMES = {"getfield","putfield","arraylength","iaload","iastore","aastore","invokevirtual","invokeinterface","final call","monitorenter","MethodHandle","athrow"};
    static int run(int k, NpeA a, int[] ia, Object[] oa, MethodHandle h) throws Throwable {
        switch (k) {
            case 0: return getf(a); case 1: putf(a); return 0; case 2: return alen(ia); case 3: return aload(ia);
            case 4: astore(ia); return 0; case 5: aastore(oa); return 0; case 6: return virt(a); case 7: return iface(a);
            case 8: return fin(a); case 9: return sync(a); case 10: return mh(h); default: return thr(null);
        }
    }
    public static void main(String[] x) throws Throwable {
        NpeA ok = new NpeA(); int[] okA = {1,2,3}; Object[] okO = new Object[2];
        MethodHandle okH = MethodHandles.constant(int.class, 5);
        int bad = 0;
        for (int round = 0; round < 2; round++) {
            if (round == 1) {   // warm everything up so C1 compiles it
                for (int i = 0; i < 30000; i++) for (int k = 0; k < 11; k++) run(k, ok, okA, okO, okH);
            }
            for (int k = 0; k < NAMES.length; k++) {
                String r;
                try { int v = run(k, null, null, null, null); r = "NO NPE (got " + v + ")"; bad++; }
                catch (NullPointerException e) { r = "NPE ok"; }
                catch (Throwable t) { r = "other: " + t; bad++; }
                System.out.println((round == 0 ? "interp " : "C1     ") + NAMES[k] + ": " + r);
            }
        }
        int caught = 0;   // many NPEs from compiled code
        for (int i = 0; i < 10000; i++) { try { getf((i & 1) == 0 ? null : ok); } catch (NullPointerException e) { caught++; } }
        System.out.println("loop NPEs caught: " + caught + " (expect 5000)");
        System.out.println(bad == 0 && caught == 5000 ? "ALL OK" : "FAILURES: " + bad);
    }
}
