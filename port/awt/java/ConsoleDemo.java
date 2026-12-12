// Copyright (c) 2026, Andrew Youll. Licensed as OpenJDK: GPLv2 with the Classpath Exception.
// ConsoleDemo: a command line Java program (no windows), for RiscJAR's TaskWindow launchers.
public class ConsoleDemo {
    public static void main(String[] a) throws Exception {
        System.out.println("ConsoleDemo: a command line Java program");
        System.out.println("Java " + System.getProperty("java.version") + " on " + System.getProperty("os.name"));
        System.out.println("JAR: " + System.getProperty("java.class.path"));
        for (int i = 1; i <= 20; i++) {
            System.out.println("tick " + i);
            Thread.sleep(1000);
        }
        System.out.println("Done.");
    }
}
