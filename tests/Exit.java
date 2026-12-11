public class Exit {
    public static void main(String[] a) throws Exception {
        Thread t = new Thread(() -> { System.out.println("exiting from a Java thread"); System.out.flush(); System.exit(3); });
        t.start(); t.join(); Thread.sleep(10000);
    }
}
