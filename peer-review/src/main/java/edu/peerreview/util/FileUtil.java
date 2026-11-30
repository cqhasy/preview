package edu.peerreview.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.stream.Stream;

/** 自制文件工具类（第 4 章 文件 IO、第 9 章 自制复用组件）。 */
public final class FileUtil {

    private FileUtil() {}

    /** 确保目录存在（含多级父目录）。 */
    public static void ensureDirectory(Path dir) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建目录 " + dir + "：" + e.getMessage(), e);
        }
    }

    /** 把用户选择的附件复制到指定目录，返回相对运行目录的路径字符串；目录中同名文件自动加序号。 */
    public static String storeAttachment(Path source, Path targetDir) {
        ensureDirectory(targetDir);
        String name = source.getFileName().toString();
        Path target = targetDir.resolve(name);
        int i = 1;
        while (Files.exists(target)) {
            int dot = name.lastIndexOf('.');
            String base = dot > 0 ? name.substring(0, dot) : name;
            String ext = dot > 0 ? name.substring(dot) : "";
            target = targetDir.resolve(base + "(" + i++ + ")" + ext);
        }
        try {
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("保存附件失败：" + e.getMessage(), e);
        }
        return target.toString();
    }

    /** 文件是否存在且非空。 */
    public static boolean isNonEmptyFile(String path) {
        if (path == null || path.isBlank()) return false;
        Path p = Paths.get(path);
        return Files.isRegularFile(p) && p.toFile().length() > 0;
    }

    /** 读取整个文本文件（UTF-8）。 */
    public static String readText(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("读取文件失败 " + path + "：" + e.getMessage(), e);
        }
    }

    /** 读取 classpath 中的文本资源（UTF-8）。 */
    public static String readResource(String resource) {
        try (InputStream in = FileUtil.class.getResourceAsStream(resource)) {
            if (in == null) throw new IllegalStateException("缺少资源 " + resource);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("读取资源失败 " + resource + "：" + e.getMessage(), e);
        }
    }

    /** 写文本文件（UTF-8，覆盖）。 */
    public static void writeText(Path path, String content) {
        try {
            if (path.getParent() != null) Files.createDirectories(path.getParent());
            Files.writeString(path, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写入文件失败 " + path + "：" + e.getMessage(), e);
        }
    }

    /** 删除文件（忽略不存在）。 */
    public static void deleteIfExists(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 附件删除失败不影响业务
        }
    }

    /** 递归删除目录。 */
    public static void deleteRecursively(Path dir) {
        if (!Files.exists(dir)) return;
        try (Stream<Path> s = Files.walk(dir)) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> deleteIfExists(p));
        } catch (IOException ignored) {
            // 忽略
        }
    }

    /** SHA-256 十六进制摘要（用于口令散列，不存明文）。 */
    public static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JDK 缺少 SHA-256", e);
        }
    }
}
