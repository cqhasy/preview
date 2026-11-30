package edu.peerreview.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 简单日志模块（拓展功能）。单例模式。同时输出到控制台与日志文件（追加写）。
 * 级别：DEBUG < INFO < WARN < ERROR。
 */
public final class AppLogger {

    public enum Level { DEBUG(0), INFO(1), WARN(2), ERROR(3);
        final int v; Level(int v) { this.v = v; }
        static Level parse(String s, Level def) {
            if (s == null) return def;
            try { return valueOf(s.trim().toUpperCase()); } catch (IllegalArgumentException e) { return def; }
        }
    }

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static AppLogger instance;

    private final Object lock = new Object();
    private volatile Level level = Level.INFO;
    private volatile Path file;          // null 表示仅控制台
    private volatile boolean console = true;

    private AppLogger() {}

    public static synchronized AppLogger getInstance() {
        if (instance == null) instance = new AppLogger();
        return instance;
    }

    public void configure(String filePath, String levelName, boolean console) {
        this.level = Level.parse(levelName, Level.INFO);
        this.console = console;
        if (filePath != null && !filePath.isBlank()) {
            this.file = Paths.get(filePath.trim());
            if (this.file.getParent() != null) FileUtil.ensureDirectory(this.file.getParent());
        }
    }

    public void debug(String msg) { log(Level.DEBUG, msg, null); }
    public void info(String msg)  { log(Level.INFO, msg, null); }
    public void warn(String msg)  { log(Level.WARN, msg, null); }
    public void error(String msg, Throwable t) { log(Level.ERROR, msg, t); }

    private void log(Level l, String msg, Throwable t) {
        if (l.v < level.v) return;
        String line = String.format("%s [%s] %s%s", LocalDateTime.now().format(TS), l, msg,
                t == null ? "" : " :: " + t.getClass().getSimpleName() + ": " + t.getMessage());
        synchronized (lock) {
            if (console) {
                System.err.println(line);
                if (t != null) t.printStackTrace(System.err);
            }
            if (file != null) {
                try {
                    Files.writeString(file, line + System.lineSeparator(), StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                } catch (IOException ignored) {
                    // 日志写失败不能影响业务
                }
            }
        }
    }
}
