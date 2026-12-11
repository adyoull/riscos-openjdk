public class Gc {
    static volatile Object sink;
    public static void main(String[] a) throws Exception {
        Thread t = new Thread(() -> { for (int i = 0; i < 20; i++) { System.gc(); try { Thread.sleep(20); } catch (Exception e) {} } });
        t.start();
        long t0 = System.nanoTime(); long sum = 0;
        for (int r = 0; r < 300; r++) {
            for (int i = 0; i < 20000; i++) { sink = new int[8]; sum += i; }   // C1 loop with safepoint polls
        }
        t.join();
        System.out.println("gc test done sum=" + sum + " " + (System.nanoTime() - t0) / 1000000 + " ms");
    }
}
