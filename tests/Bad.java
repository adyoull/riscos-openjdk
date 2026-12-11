public class Bad {
    public static void main(String[] a) {
        jdk.internal.misc.Unsafe u = jdk.internal.misc.Unsafe.getUnsafe();
        System.out.println("page0 word: " + Integer.toHexString(u.getInt(8L)));
        System.out.flush();
        System.out.println("bad read: " + u.getInt(0xFDFDFE04L));
    }
}
