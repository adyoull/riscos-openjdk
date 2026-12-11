public class Hi {
    public static void main(String[] a) {
        jdk.internal.misc.Unsafe u = jdk.internal.misc.Unsafe.getUnsafe();
        long addr = Long.decode(a[0]);
        System.out.println("reading " + Long.toHexString(addr)); System.out.flush();
        System.out.println("value " + Integer.toHexString(u.getInt(addr)));
    }
}
