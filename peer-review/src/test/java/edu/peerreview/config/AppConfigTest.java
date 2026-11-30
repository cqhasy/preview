package edu.peerreview.config;

import edu.peerreview.AppException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** 本地配置文件读写测试（第 4 章）。 */
class AppConfigTest {

    @TempDir
    Path dir;

    @Test
    void loadsValuesFromExistingFile() throws Exception {
        Path f = dir.resolve("app.properties");
        Files.writeString(f, "db.user=root\nallocation.reviews-per-submission=5\nai.enabled=true\n");
        AppConfig cfg = AppConfig.load(f);
        assertEquals("root", cfg.get("db.user"));
        assertEquals(5, cfg.getInt("allocation.reviews-per-submission", 1));
        assertTrue(cfg.getBoolean("ai.enabled", false));
        assertEquals("fallback", cfg.get("missing.key", "fallback"));
    }

    @Test
    void missingRequiredKeyThrows() {
        AppConfig cfg = AppConfig.load(write("a=1\n"));
        AppException ex = assertThrows(AppException.class, () -> cfg.get("db.url"));
        assertTrue(ex.getMessage().contains("db.url"));
    }

    @Test
    void invalidIntegerThrows() {
        AppConfig cfg = AppConfig.load(write("n=abc\n"));
        assertThrows(AppException.class, () -> cfg.getInt("n", 0));
    }

    @Test
    void blankValueUsesDefault() {
        AppConfig cfg = AppConfig.load(write("x=   \n"));
        assertEquals("d", cfg.get("x", "d"));
    }

    @Test
    void createsFileFromTemplateWhenMissing() {
        Path f = dir.resolve("config").resolve("app.properties");
        AppConfig cfg = AppConfig.load(f);
        assertTrue(Files.exists(f));
        assertTrue(cfg.get("db.url").startsWith("jdbc:mysql://"));
        assertEquals("normalized", cfg.get("scoring.strategy", "normalized"));
        assertEquals("logs/app.log", cfg.get("log.file", ""));
    }

    @Test
    void setAndSaveRoundTrip() {
        Path f = write("k=1\n");
        AppConfig cfg = AppConfig.load(f);
        cfg.set("k", "2");
        cfg.save();
        assertEquals("2", AppConfig.load(f).get("k"));
    }

    private Path write(String content) {
        Path f = dir.resolve("p.properties");
        FileUtil.write(f, content);
        return f;
    }

    private static final class FileUtil {
        static void write(Path p, String s) {
            try { Files.writeString(p, s); } catch (Exception e) { throw new RuntimeException(e); }
        }
    }
}
