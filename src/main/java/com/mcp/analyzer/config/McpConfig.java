package com.mcp.analyzer.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.Yaml;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * MCP配置管理器
 * 负责读取和管理系统配置
 */
public class McpConfig {
    private static final Logger logger = LoggerFactory.getLogger(McpConfig.class);

    private final String projectPath;
    private final Map<String, Object> configMap;

    // 默认配置
    private static final Map<String, Object> DEFAULT_CONFIG = new HashMap<>();
    static {
        DEFAULT_CONFIG.put("cache.enabled", true);
        DEFAULT_CONFIG.put("cache.directory", System.getProperty("user.home") + "/.mcp-analyzer/cache");
        DEFAULT_CONFIG.put("cache.memory.maxSize", 10000);
        DEFAULT_CONFIG.put("cache.disk.enabled", true);

        DEFAULT_CONFIG.put("decompiler.engine", "cfr");
        DEFAULT_CONFIG.put("decompiler.options.comments", true);
        DEFAULT_CONFIG.put("decompiler.options.showVersion", false);

        DEFAULT_CONFIG.put("indexer.excludeTestJars", true);
        DEFAULT_CONFIG.put("indexer.excludeSourceJars", true);
        DEFAULT_CONFIG.put("indexer.excludeJavadocJars", true);

        DEFAULT_CONFIG.put("server.logLevel", "INFO");
        DEFAULT_CONFIG.put("server.maxRequestSize", "10MB");
    }

    public McpConfig(String projectPath) {
        this.projectPath = projectPath;
        this.configMap = new HashMap<>(DEFAULT_CONFIG);

        loadConfiguration();

        logger.info("配置管理器初始化完成，项目路径: {}", projectPath);
    }

    /**
     * 加载配置文件
     */
    private void loadConfiguration() {
        // 尝试从多个位置加载配置文件
        String[] configPaths = {
            projectPath + "/mcp-analyzer.yml",
            projectPath + "/mcp-analyzer.yaml",
            projectPath + "/.mcp-analyzer/config.yml",
            System.getProperty("user.home") + "/.mcp-analyzer/config.yml"
        };

        for (String configPath : configPaths) {
            if (loadConfigFromFile(configPath)) {
                logger.info("已加载配置文件: {}", configPath);
                return;
            }
        }

        logger.info("未找到配置文件，使用默认配置");
    }

    /**
     * 从指定文件加载配置
     */
    private boolean loadConfigFromFile(String configPath) {
        Path path = Paths.get(configPath);

        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            return false;
        }

        try (InputStream inputStream = Files.newInputStream(path)) {
            Yaml yaml = new Yaml();
            Map<String, Object> loadedConfig = yaml.load(inputStream);

            if (loadedConfig != null) {
                // 合并配置，loaded配置优先
                mergeConfig(configMap, loadedConfig);
                return true;
            }

        } catch (Exception e) {
            logger.warn("加载配置文件失败: {}", configPath, e);
        }

        return false;
    }

    /**
     * 合并配置
     */
    @SuppressWarnings("unchecked")
    private void mergeConfig(Map<String, Object> target, Map<String, Object> source) {
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (value instanceof Map && target.get(key) instanceof Map) {
                // 递归合并嵌套Map
                mergeConfig((Map<String, Object>) target.get(key), (Map<String, Object>) value);
            } else {
                target.put(key, value);
            }
        }
    }

    /**
     * 获取字符串配置项
     */
    public String getString(String key) {
        return getString(key, null);
    }

    /**
     * 获取字符串配置项（带默认值）
     */
    public String getString(String key, String defaultValue) {
        Object value = getConfigValue(key);
        return value != null ? value.toString() : defaultValue;
    }

    /**
     * 获取整数配置项
     */
    public int getInt(String key) {
        return getInt(key, 0);
    }

    /**
     * 获取整数配置项（带默认值）
     */
    public int getInt(String key, int defaultValue) {
        Object value = getConfigValue(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException e) {
                logger.warn("配置项 {} 的值不是有效的整数: {}", key, value);
            }
        }
        return defaultValue;
    }

    /**
     * 获取长整数配置项
     */
    public long getLong(String key) {
        return getLong(key, 0L);
    }

    /**
     * 获取长整数配置项（带默认值）
     */
    public long getLong(String key, long defaultValue) {
        Object value = getConfigValue(key);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException e) {
                logger.warn("配置项 {} 的值不是有效的长整数: {}", key, value);
            }
        }
        return defaultValue;
    }

    /**
     * 获取布尔配置项
     */
    public boolean getBoolean(String key) {
        return getBoolean(key, false);
    }

    /**
     * 获取布尔配置项（带默认值）
     */
    public boolean getBoolean(String key, boolean defaultValue) {
        Object value = getConfigValue(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof String) {
            return Boolean.parseBoolean((String) value);
        }
        return defaultValue;
    }

    /**
     * 获取双精度浮点配置项
     */
    public double getDouble(String key) {
        return getDouble(key, 0.0);
    }

    /**
     * 获取双精度浮点配置项（带默认值）
     */
    public double getDouble(String key, double defaultValue) {
        Object value = getConfigValue(key);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException e) {
                logger.warn("配置项 {} 的值不是有效的双精度数: {}", key, value);
            }
        }
        return defaultValue;
    }

    /**
     * 获取配置值（支持嵌套键，如 "cache.memory.maxSize"）
     */
    @SuppressWarnings("unchecked")
    private Object getConfigValue(String key) {
        String[] keys = key.split("\\.");
        Object current = configMap;

        for (String k : keys) {
            if (current instanceof Map) {
                current = ((Map<String, Object>) current).get(k);
            } else {
                return null;
            }
        }

        return current;
    }

    /**
     * 设置配置项
     */
    @SuppressWarnings("unchecked")
    public void setConfig(String key, Object value) {
        String[] keys = key.split("\\.");
        Map<String, Object> current = configMap;

        // 导航到目标位置
        for (int i = 0; i < keys.length - 1; i++) {
            String k = keys[i];
            Object next = current.get(k);

            if (!(next instanceof Map)) {
                next = new HashMap<String, Object>();
                current.put(k, next);
            }

            current = (Map<String, Object>) next;
        }

        // 设置最终值
        current.put(keys[keys.length - 1], value);

        logger.debug("设置配置项: {} = {}", key, value);
    }

    /**
     * 获取项目路径
     */
    public String getProjectPath() {
        return projectPath;
    }

    /**
     * 获取缓存配置
     */
    public CacheConfig getCacheConfig() {
        return new CacheConfig(
            getBoolean("cache.enabled", true),
            getString("cache.directory", System.getProperty("user.home") + "/.mcp-analyzer/cache"),
            getInt("cache.memory.maxSize", 10000),
            getBoolean("cache.disk.enabled", true)
        );
    }

    /**
     * 获取反编译器配置
     */
    public DecompilerConfig getDecompilerConfig() {
        return new DecompilerConfig(
            getString("decompiler.engine", "cfr"),
            getBoolean("decompiler.options.comments", true),
            getBoolean("decompiler.options.showVersion", false)
        );
    }

    /**
     * 获取索引器配置
     */
    public IndexerConfig getIndexerConfig() {
        return new IndexerConfig(
            getBoolean("indexer.excludeTestJars", true),
            getBoolean("indexer.excludeSourceJars", true),
            getBoolean("indexer.excludeJavadocJars", true)
        );
    }

    /**
     * 获取服务器配置
     */
    public ServerConfig getServerConfig() {
        return new ServerConfig(
            getString("server.logLevel", "INFO"),
            getString("server.maxRequestSize", "10MB")
        );
    }

    /**
     * 获取所有配置
     */
    public Map<String, Object> getAllConfig() {
        return new HashMap<>(configMap);
    }

    /**
     * 生成默认配置文件
     */
    public void generateDefaultConfigFile(String filePath) throws IOException {
        Map<String, Object> defaultConfig = new HashMap<>();

        // 缓存配置
        Map<String, Object> cache = new HashMap<>();
        cache.put("enabled", true);
        cache.put("directory", "~/.mcp-analyzer/cache");
        Map<String, Object> memory = new HashMap<>();
        memory.put("maxSize", 10000);
        cache.put("memory", memory);
        Map<String, Object> disk = new HashMap<>();
        disk.put("enabled", true);
        cache.put("disk", disk);
        defaultConfig.put("cache", cache);

        // 反编译器配置
        Map<String, Object> decompiler = new HashMap<>();
        decompiler.put("engine", "cfr");
        Map<String, Object> options = new HashMap<>();
        options.put("comments", true);
        options.put("showVersion", false);
        decompiler.put("options", options);
        defaultConfig.put("decompiler", decompiler);

        // 索引器配置
        Map<String, Object> indexer = new HashMap<>();
        indexer.put("excludeTestJars", true);
        indexer.put("excludeSourceJars", true);
        indexer.put("excludeJavadocJars", true);
        defaultConfig.put("indexer", indexer);

        // 服务器配置
        Map<String, Object> server = new HashMap<>();
        server.put("logLevel", "INFO");
        server.put("maxRequestSize", "10MB");
        defaultConfig.put("server", server);

        // 写入文件
        Yaml yaml = new Yaml();
        try (FileWriter writer = new FileWriter(filePath)) {
            yaml.dump(defaultConfig, writer);
        }

        logger.info("已生成默认配置文件: {}", filePath);
    }

    // 配置类
    public static class CacheConfig {
        public final boolean enabled;
        public final String directory;
        public final int memoryMaxSize;
        public final boolean diskEnabled;

        public CacheConfig(boolean enabled, String directory, int memoryMaxSize, boolean diskEnabled) {
            this.enabled = enabled;
            this.directory = directory;
            this.memoryMaxSize = memoryMaxSize;
            this.diskEnabled = diskEnabled;
        }
    }

    public static class DecompilerConfig {
        public final String engine;
        public final boolean comments;
        public final boolean showVersion;

        public DecompilerConfig(String engine, boolean comments, boolean showVersion) {
            this.engine = engine;
            this.comments = comments;
            this.showVersion = showVersion;
        }
    }

    public static class IndexerConfig {
        public final boolean excludeTestJars;
        public final boolean excludeSourceJars;
        public final boolean excludeJavadocJars;

        public IndexerConfig(boolean excludeTestJars, boolean excludeSourceJars, boolean excludeJavadocJars) {
            this.excludeTestJars = excludeTestJars;
            this.excludeSourceJars = excludeSourceJars;
            this.excludeJavadocJars = excludeJavadocJars;
        }
    }

    public static class ServerConfig {
        public final String logLevel;
        public final String maxRequestSize;

        public ServerConfig(String logLevel, String maxRequestSize) {
            this.logLevel = logLevel;
            this.maxRequestSize = maxRequestSize;
        }
    }
}
