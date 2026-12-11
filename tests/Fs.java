/*
 * Copyright (c) 2026, Andrew Youll. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the "Classpath" exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */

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
