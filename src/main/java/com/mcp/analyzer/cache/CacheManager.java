package com.mcp.analyzer.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.mcp.analyzer.analyzer.ClassInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 缓存管理器
 * 管理反编译结果和类信息的内存缓存和磁盘缓存
 */
public class CacheManager {
    private static final Logger logger = LoggerFactory.getLogger(CacheManager.class);

    // 内存缓存
    private final Cache<String, ClassInfo> classInfoCache;
    private final Cache<String, String> sourceCodeCache;
    private final Cache<String, String> classIndexCache;

    // 磁盘缓存配置
    private final String cacheDirectory;
    private final boolean enableDiskCache;

    // 缓存统计
    private final Map<String, Long> cacheStats = new ConcurrentHashMap<>();

    public CacheManager() {
        this(true, System.getProperty("user.home") + "/.mcp-analyzer/cache");
    }

    public CacheManager(boolean enableDiskCache, String cacheDirectory) {
        this.enableDiskCache = enableDiskCache;
        this.cacheDirectory = cacheDirectory;

        // 初始化内存缓存
        this.classInfoCache = Caffeine.newBuilder()
            .maximumSize(10_000)                    // 最大缓存10000个类信息
            .expireAfterWrite(Duration.ofHours(2))  // 2小时后过期
            .recordStats()                          // 启用统计
            .build();

        this.sourceCodeCache = Caffeine.newBuilder()
            .maximumSize(5_000)                     // 最大缓存5000个源码
            .expireAfterWrite(Duration.ofMinutes(30)) // 30分钟后过期
            .recordStats()
            .build();

        this.classIndexCache = Caffeine.newBuilder()
            .maximumSize(50_000)                    // 最大缓存50000个类索引
            .expireAfterWrite(Duration.ofHours(6))  // 6小时后过期
            .recordStats()
            .build();

        // 初始化磁盘缓存目录
        if (enableDiskCache) {
            initializeDiskCache();
        }

        // 初始化统计
        initializeStats();

        logger.info("缓存管理器初始化完成，磁盘缓存: {}, 缓存目录: {}", enableDiskCache, cacheDirectory);
    }

    /**
     * 获取类信息，优先从缓存获取
     */
    public ClassInfo getClassInfo(String className) {
        // 先从内存缓存获取
        ClassInfo classInfo = classInfoCache.getIfPresent(className);
        if (classInfo != null) {
            incrementStat("classInfo.memory.hit");
            return classInfo;
        }

        // 再从磁盘缓存获取
        if (enableDiskCache) {
            classInfo = loadClassInfoFromDisk(className);
            if (classInfo != null) {
                // 加载到内存缓存
                classInfoCache.put(className, classInfo);
                incrementStat("classInfo.disk.hit");
                return classInfo;
            }
        }

        incrementStat("classInfo.miss");
        return null;
    }

    /**
     * 缓存类信息
     */
    public void putClassInfo(String className, ClassInfo classInfo) {
        // 存入内存缓存
        classInfoCache.put(className, classInfo);

        // 存入磁盘缓存
        if (enableDiskCache) {
            saveClassInfoToDisk(className, classInfo);
        }

        incrementStat("classInfo.put");
        logger.debug("缓存类信息: {}", className);
    }

    /**
     * 获取源代码，优先从缓存获取
     */
    public String getSourceCode(String className) {
        // 先从内存缓存获取
        String sourceCode = sourceCodeCache.getIfPresent(className);
        if (sourceCode != null) {
            incrementStat("sourceCode.memory.hit");
            return sourceCode;
        }

        // 再从磁盘缓存获取
        if (enableDiskCache) {
            sourceCode = loadSourceCodeFromDisk(className);
            if (sourceCode != null) {
                // 加载到内存缓存
                sourceCodeCache.put(className, sourceCode);
                incrementStat("sourceCode.disk.hit");
                return sourceCode;
            }
        }

        incrementStat("sourceCode.miss");
        return null;
    }

    /**
     * 缓存源代码
     */
    public void putSourceCode(String className, String sourceCode) {
        // 存入内存缓存
        sourceCodeCache.put(className, sourceCode);

        // 存入磁盘缓存
        if (enableDiskCache) {
            saveSourceCodeToDisk(className, sourceCode);
        }

        incrementStat("sourceCode.put");
        logger.debug("缓存源代码: {}, 长度: {}", className, sourceCode.length());
    }

    /**
     * 获取类索引
     */
    public String getClassIndex(String className) {
        String jarPath = classIndexCache.getIfPresent(className);
        if (jarPath != null) {
            incrementStat("classIndex.hit");
        } else {
            incrementStat("classIndex.miss");
        }
        return jarPath;
    }

    /**
     * 缓存类索引
     */
    public void putClassIndex(String className, String jarPath) {
        classIndexCache.put(className, jarPath);
        incrementStat("classIndex.put");
    }

    /**
     * 批量缓存类索引
     */
    public void putAllClassIndex(Map<String, String> classToJarMap) {
        classIndexCache.putAll(classToJarMap);
        incrementStat("classIndex.putAll", classToJarMap.size());
        logger.info("批量缓存类索引: {} 个类", classToJarMap.size());
    }

    /**
     * 清理缓存
     */
    public void clearCache() {
        classInfoCache.invalidateAll();
        sourceCodeCache.invalidateAll();
        classIndexCache.invalidateAll();

        if (enableDiskCache) {
            clearDiskCache();
        }

        logger.info("缓存已清理");
    }

    /**
     * 获取缓存统计信息
     */
    public Map<String, Object> getCacheStats() {
        Map<String, Object> stats = new ConcurrentHashMap<>(cacheStats);

        // 添加内存缓存统计
        stats.put("classInfo.memory.size", classInfoCache.estimatedSize());
        stats.put("classInfo.memory.hitRate", classInfoCache.stats().hitRate());

        stats.put("sourceCode.memory.size", sourceCodeCache.estimatedSize());
        stats.put("sourceCode.memory.hitRate", sourceCodeCache.stats().hitRate());

        stats.put("classIndex.memory.size", classIndexCache.estimatedSize());
        stats.put("classIndex.memory.hitRate", classIndexCache.stats().hitRate());

        return stats;
    }

    /**
     * 初始化磁盘缓存
     */
    private void initializeDiskCache() {
        try {
            Path cachePath = Paths.get(cacheDirectory);
            if (!Files.exists(cachePath)) {
                Files.createDirectories(cachePath);
                logger.info("创建磁盘缓存目录: {}", cacheDirectory);
            }

            // 创建子目录
            Files.createDirectories(cachePath.resolve("classinfo"));
            Files.createDirectories(cachePath.resolve("sourcecode"));

        } catch (IOException e) {
            logger.error("初始化磁盘缓存失败", e);
            throw new RuntimeException("初始化磁盘缓存失败", e);
        }
    }

    /**
     * 从磁盘加载类信息
     */
    private ClassInfo loadClassInfoFromDisk(String className) {
        if (!enableDiskCache) return null;

        try {
            String fileName = className.replace('.', '_') + ".ser";
            Path filePath = Paths.get(cacheDirectory, "classinfo", fileName);

            if (!Files.exists(filePath)) {
                return null;
            }

            try (ObjectInputStream ois = new ObjectInputStream(Files.newInputStream(filePath))) {
                return (ClassInfo) ois.readObject();
            }

        } catch (Exception e) {
            logger.debug("从磁盘加载类信息失败: {}", className, e);
            return null;
        }
    }

    /**
     * 保存类信息到磁盘
     */
    private void saveClassInfoToDisk(String className, ClassInfo classInfo) {
        if (!enableDiskCache) return;

        try {
            String fileName = className.replace('.', '_') + ".ser";
            Path filePath = Paths.get(cacheDirectory, "classinfo", fileName);

            try (ObjectOutputStream oos = new ObjectOutputStream(Files.newOutputStream(filePath))) {
                oos.writeObject(classInfo);
            }

        } catch (Exception e) {
            logger.debug("保存类信息到磁盘失败: {}", className, e);
        }
    }

    /**
     * 从磁盘加载源代码
     */
    private String loadSourceCodeFromDisk(String className) {
        if (!enableDiskCache) return null;

        try {
            String fileName = className.replace('.', '_') + ".java";
            Path filePath = Paths.get(cacheDirectory, "sourcecode", fileName);

            if (!Files.exists(filePath)) {
                return null;
            }

            return new String(Files.readAllBytes(filePath), "UTF-8");

        } catch (Exception e) {
            logger.debug("从磁盘加载源代码失败: {}", className, e);
            return null;
        }
    }

    /**
     * 保存源代码到磁盘
     */
    private void saveSourceCodeToDisk(String className, String sourceCode) {
        if (!enableDiskCache) return;

        try {
            String fileName = className.replace('.', '_') + ".java";
            Path filePath = Paths.get(cacheDirectory, "sourcecode", fileName);

            Files.write(filePath, sourceCode.getBytes("UTF-8"));

        } catch (Exception e) {
            logger.debug("保存源代码到磁盘失败: {}", className, e);
        }
    }

    /**
     * 清理磁盘缓存
     */
    private void clearDiskCache() {
        try {
            Path cachePath = Paths.get(cacheDirectory);
            if (Files.exists(cachePath)) {
                Files.walk(cachePath)
                    .filter(Files::isRegularFile)
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                        } catch (IOException e) {
                            logger.debug("删除缓存文件失败: {}", path, e);
                        }
                    });
            }
        } catch (IOException e) {
            logger.error("清理磁盘缓存失败", e);
        }
    }

    /**
     * 初始化统计
     */
    private void initializeStats() {
        cacheStats.put("classInfo.memory.hit", 0L);
        cacheStats.put("classInfo.disk.hit", 0L);
        cacheStats.put("classInfo.miss", 0L);
        cacheStats.put("classInfo.put", 0L);

        cacheStats.put("sourceCode.memory.hit", 0L);
        cacheStats.put("sourceCode.disk.hit", 0L);
        cacheStats.put("sourceCode.miss", 0L);
        cacheStats.put("sourceCode.put", 0L);

        cacheStats.put("classIndex.hit", 0L);
        cacheStats.put("classIndex.miss", 0L);
        cacheStats.put("classIndex.put", 0L);
    }

    /**
     * 增加统计计数
     */
    private void incrementStat(String key) {
        incrementStat(key, 1);
    }

    /**
     * 增加统计计数
     */
    private void incrementStat(String key, long delta) {
        cacheStats.merge(key, delta, Long::sum);
    }
}
