public class Par {
    static int fib(int n) { return n < 2 ? n : fib(n - 1) + fib(n - 2); }
    static long work(int jobs) throws Exception {
        final int[] out = new int[jobs];
        Thread[] t = new Thread[jobs];
        long t0 = System.nanoTime();
        for (int i = 0; i < jobs; i++) {
            final int k = i;
            t[i] = new Thread(() -> { int s = 0; for (int r = 0; r < 16 / jobs; r++) s += fib(30); out[k] = s; }, "par" + i);
            t[i].start();
        }
        for (Thread x : t) x.join();
        long ms = (System.nanoTime() - t0) / 1000000;
        int sum = 0; for (int v : out) sum += v;
        System.out.println(jobs + " thread(s): 16 x fib(30) = " + sum + " in " + ms + " ms");
        return ms;
    }
    public static void main(String[] a) throws Exception {
        System.out.println("availableProcessors = " + Runtime.getRuntime().availableProcessors());
        work(1);                       // warm-up, gets fib compiled
        long one = work(1), four = work(4);
        System.out.printf("speed-up with 4 threads: %.2f%n", (double) one / four);
    }
}
