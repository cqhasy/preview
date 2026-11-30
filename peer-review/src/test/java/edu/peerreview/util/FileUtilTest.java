package edu.peerreview.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** 自制文件工具类测试（第 4 章 文件 IO）。 */
class FileUtilTest {

    @TempDir
    Path dir;

    @Test
    void sha256KnownVector() {
        // "123456" 的 SHA-256，与 seed.sql 中的口令散列一致
        assertEquals("8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92", FileUtil.sha256("123456"));
        assertEquals(64, FileUtil.sha256("任意文本").length());
    }

    @Test
    void writeAndReadText() {
        Path f = dir.resolve("sub/a.txt");
        FileUtil.writeText(f, "你好\nworld");
        assertEquals("你好\nworld", FileUtil.readText(f));
    }

    @Test
    void storeAttachmentCopiesAndRenamesDuplicates() {
        Path src = dir.resolve("report.pdf");
        FileUtil.writeText(src, "x");
        Path target = dir.resolve("attachments");
        String p1 = FileUtil.storeAttachment(src, target);
        String p2 = FileUtil.storeAttachment(src, target);
        assertNotEquals(p1, p2);
        assertTrue(Files.exists(Path.of(p1)));
        assertTrue(Files.exists(Path.of(p2)));
        assertTrue(p2.contains("(1)"), p2);
    }

    @Test
    void nonEmptyFileCheck() {
        Path f = dir.resolve("f.txt");
        FileUtil.writeText(f, "data");
        assertTrue(FileUtil.isNonEmptyFile(f.toString()));
        assertFalse(FileUtil.isNonEmptyFile(dir.resolve("missing.txt").toString()));
        assertFalse(FileUtil.isNonEmptyFile(""));
    }

    @Test
    void deleteRecursively() {
        Path d = dir.resolve("x/y");
        FileUtil.writeText(d.resolve("z.txt"), "1");
        FileUtil.deleteRecursively(dir.resolve("x"));
        assertFalse(Files.exists(dir.resolve("x")));
    }
}
