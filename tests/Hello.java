public class Hello {
    public static void main(String[] a) {
        System.out.println("Hello from " + System.getProperty("java.vm.name") + " " + System.getProperty("java.version") + " on " + System.getProperty("os.arch"));
    }
}
