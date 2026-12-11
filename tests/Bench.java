public class Bench {
    static int fib(int n) { return n < 2 ? n : fib(n-1) + fib(n-2); }
    public static void main(String[] a) {
        for (int r = 0; r < 3; r++) {
            long t = System.nanoTime();
            int f = fib(27);
            java.util.HashMap<Integer,Integer> m = new java.util.HashMap<>();
            for (int i = 0; i < 200000; i++) m.merge(i % 1000, i / 7, Integer::sum);
            long d = (System.nanoTime() - t) / 1000000;
            System.out.println("run " + r + ": fib(27)=" + f + " map=" + m.size() + " " + d + " ms");
        }
    }
}
