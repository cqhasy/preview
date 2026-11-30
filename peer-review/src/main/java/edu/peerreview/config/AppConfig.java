package edu.peerreview.config;

import edu.peerreview.AppException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * 本地配置文件（第 4 章 文件 IO）。
 * <p>
 * 单例模式（第 6/9 章）：整个进程只持有一份配置。
 * 启动时读取工作目录下 config/app.properties；若不存在，则从 classpath 复制默认模板后再读取。
 * 数据库连接参数、AI 接口参数、评分策略等全部在此维护，修改无需重新编译。
 */
public final class AppConfig {

    public static final Path DEFAULT_CONFIG_PATH = Paths.get("config", "app.properties");
    private static final String TEMPLATE_RESOURCE = "/config.default.properties";

    private static AppConfig instance;

    private final Path file;
    private final Properties props;

    private AppConfig(Path file, Properties props) {
        this.file = file;
        this.props = props;
    }

    /** 全局单例入口。 */
    public static synchronized AppConfig getInstance() {
        if (instance == null) {
            instance = load(DEFAULT_CONFIG_PATH);
        }
        return instance;
    }

    /** 测试用：重置单例，下次 getInstance 重新从磁盘加载。 */
    public static synchronized void resetForTest() {
        instance = null;
    }

    /**
     * 从指定路径加载；文件不存在时先从模板复制。
     * 复制或读取失败均视为配置异常（防御性编程：不让损坏的配置悄悄进入系统）。
     */
    public static AppConfig load(Path path) {
        try {
            if (!Files.exists(path)) {
                createFromTemplate(path);
            }
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(path)) {
                p.load(in);
            }
            return new AppConfig(path, p);
        } catch (IOException e) {
            throw new AppException("无法读取配置文件 " + path + "：" + e.getMessage(), e);
        }
    }

    private static void createFromTemplate(Path path) throws IOException {
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        try (InputStream in = AppConfig.class.getResourceAsStream(TEMPLATE_RESOURCE)) {
            if (in == null) {
                throw new IOException("classpath 中缺少模板 " + TEMPLATE_RESOURCE);
            }
            Files.copy(in, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public Path getFile() { return file; }

    public String get(String key) {
        String v = props.getProperty(key);
        if (v == null) {
            throw new AppException("配置项缺失：" + key + "（请检查 " + file + "）");
        }
        return v.trim();
    }

    public String get(String key, String def) {
        String v = props.getProperty(key);
        return v == null || v.isBlank() ? def : v.trim();
    }

    public int getInt(String key, int def) {
        String v = get(key, null);
        if (v == null) return def;
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            throw new AppException("配置项 " + key + " 不是整数：" + v, e);
        }
    }

    public boolean getBoolean(String key, boolean def) {
        String v = get(key, null);
        return v == null ? def : Boolean.parseBoolean(v);
    }

    public void set(String key, String value) { props.setProperty(key, value); }

    /** 把当前配置写回本地文件（供“设置”功能使用）。 */
    public void save() {
        try (OutputStream out = Files.newOutputStream(file)) {
            props.store(out, "AI 辅助同伴互评工具 配置文件");
        } catch (IOException e) {
            throw new AppException("无法写入配置文件 " + file + "：" + e.getMessage(), e);
        }
    }
}
