import java.io.File;
import java.nio.file.*;
public class Fs {
    public static void main(String[] a) throws Exception {
        Path p = Paths.get(a[0]);
        FileStore s = Files.getFileStore(p);
        System.out.println("FileStore total " + s.getTotalSpace() / 1048576 + " MB, usable " + s.getUsableSpace() / 1048576 + " MB, unallocated " + s.getUnallocatedSpace() / 1048576 + " MB");
        File f = p.toFile();
        System.out.println("File total " + f.getTotalSpace() / 1048576 + " MB, free " + f.getFreeSpace() / 1048576 + " MB");
        int n = 0;
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(p)) {
            System.out.println("DirectoryStream class: " + ds.getClass().getSimpleName());
            for (Path q : ds) n++;
        }
        System.out.println("entries: " + n);
        long walked = Files.walk(p, 1).count();
        System.out.println("Files.walk depth 1: " + walked);
        System.out.println("FS OK");
    }
}
