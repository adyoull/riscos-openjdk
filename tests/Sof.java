public class Sof {
    // Depth per thread: with one shared static, a thread on another core
    // could reset it between the overflow and the read (seen on MWC).
    static void down(int[] d, int n) { d[0] = n; down(d, n + 1); }
    static int overflow() {
        int[] d = new int[1];
        try { down(d, 0); } catch (StackOverflowError e) { return d[0]; }
        return -1;
    }
    public static void main(String[] a) throws Exception {
        System.out.println("first overflow, interpreted: depth " + overflow());
        for (int i = 0; i < 20000; i++) { try { down(new int[1], 0); } catch (StackOverflowError e) { break; } }  // let C1 compile down()
        int min = Integer.MAX_VALUE, max = 0;
        for (int i = 0; i < 1000; i++) { int d = overflow(); min = Math.min(min, d); max = Math.max(max, d); }
        System.out.println("1000 overflows: depth " + min + ".." + max);
        int[] got = new int[20];
        Thread[] t = new Thread[20];
        for (int i = 0; i < 20; i++) { final int k = i; t[i] = new Thread(() -> got[k] = overflow()); t[i].start(); }
        int ok = 0; for (int i = 0; i < 20; i++) { t[i].join(); if (got[i] > 100) ok++; else System.out.println("thread " + i + ": depth " + got[i]); }
        System.out.println("20 threads overflowed and ended: " + ok + " ok");
        System.out.println(min > 100 && ok == 20 ? "SOF OK" : "SOF FAILED");
    }
}
