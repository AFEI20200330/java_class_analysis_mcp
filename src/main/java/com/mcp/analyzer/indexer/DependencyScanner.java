package com.mcp.analyzer.indexer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Pattern;

/**
 * 依赖扫描器
 * 负责扫描Maven项目的所有依赖jar包，建立类名到jar包的映射关系
 */
public class DependencyScanner {
    private static final Logger logger = LoggerFactory.getLogger(DependencyScanner.class);

    private final String projectPath;
    private final String m2RepositoryPath;
    private final Pattern classFilePattern = Pattern.compile(".*\\.class$");

    public DependencyScanner(String projectPath) {
        this.projectPath = projectPath;
        this.m2RepositoryPath = System.getProperty("user.home") + "/.m2/repository";
    }

    /**
     * 扫描项目依赖，返回类名到jar包路径的映射
     */
    public Map<String, String> scanDependencies() {
        logger.info("开始扫描项目依赖: {}", projectPath);

        Map<String, String> classToJarMap = new HashMap<>();

        try {
            // 1. 获取项目依赖列表
            List<String> jarPaths = getProjectDependencies();

            // 2. 扫描每个jar包中的类
            for (String jarPath : jarPaths) {
                scanJarFile(jarPath, classToJarMap);
            }

            logger.info("依赖扫描完成，共发现 {} 个类", classToJarMap.size());

        } catch (Exception e) {
            logger.error("依赖扫描失败", e);
            throw new RuntimeException("依赖扫描失败", e);
        }

        return classToJarMap;
    }

    /**
     * 获取项目依赖的jar包路径列表
     */
    private List<String> getProjectDependencies() throws IOException, InterruptedException {
        logger.info("获取Maven依赖列表");

        List<String> jarPaths = new ArrayList<>();

        // 执行maven命令获取依赖树
        ProcessBuilder pb = new ProcessBuilder(
            "mvn", "dependency:tree",
            "-DoutputType=text",
            "-DappendOutput=false",
            "-DoutputFile=dependency-tree.txt"
        );
        pb.directory(new File(projectPath));
        pb.redirectErrorStream(true);

        Process process = pb.start();
        int exitCode = process.waitFor();

        if (exitCode != 0) {
            logger.warn("Maven依赖树命令执行失败，尝试备用方案");
            return getAlternativeDependencies();
        }

        // 解析依赖树文件
        Path dependencyTreeFile = Paths.get(projectPath, "dependency-tree.txt");
        if (Files.exists(dependencyTreeFile)) {
            jarPaths = parseDependencyTree(dependencyTreeFile);
            // 清理临时文件
            Files.deleteIfExists(dependencyTreeFile);
        }

        return jarPaths;
    }

    /**
     * 备用方案：扫描.m2目录下已下载的依赖
     */
    private List<String> getAlternativeDependencies() {
        logger.info("使用备用方案扫描.m2目录");

        List<String> jarPaths = new ArrayList<>();
        Path m2Path = Paths.get(m2RepositoryPath);

        if (!Files.exists(m2Path)) {
            logger.warn(".m2目录不存在: {}", m2RepositoryPath);
            return jarPaths;
        }

        try {
            Files.walk(m2Path)
                .filter(path -> path.toString().endsWith(".jar"))
                .filter(path -> !path.toString().contains("sources"))
                .filter(path -> !path.toString().contains("javadoc"))
                .forEach(path -> jarPaths.add(path.toString()));
        } catch (IOException e) {
            logger.error("扫描.m2目录失败", e);
        }

        return jarPaths;
    }

    /**
     * 解析Maven依赖树文件，提取jar包路径
     */
    private List<String> parseDependencyTree(Path treeFile) throws IOException {
        List<String> jarPaths = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(treeFile)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String jarPath = extractJarPath(line.trim());
                if (jarPath != null && Files.exists(Paths.get(jarPath))) {
                    jarPaths.add(jarPath);
                }
            }
        }

        return jarPaths;
    }

    /**
     * 从依赖树行中提取jar包路径
     */
    private String extractJarPath(String dependencyLine) {
        // 匹配格式: groupId:artifactId:type:version
        // 例如: com.example:my-lib:jar:1.0.0:compile
        if (dependencyLine.contains(":jar:") && !dependencyLine.contains("test")) {
            String[] parts = dependencyLine.split(":");
            if (parts.length >= 4) {
                String groupId = parts[0].replaceAll("[^a-zA-Z0-9.]", "");
                String artifactId = parts[1];
                String version = parts[3];

                // 构建jar包在.m2中的路径
                String relativePath = groupId.replace('.', '/') + "/" +
                                    artifactId + "/" + version + "/" +
                                    artifactId + "-" + version + ".jar";

                return Paths.get(m2RepositoryPath, relativePath).toString();
            }
        }

        return null;
    }

    /**
     * 扫描单个jar包中的所有类
     */
    private void scanJarFile(String jarPath, Map<String, String> classToJarMap) {
        logger.debug("扫描jar包: {}", jarPath);

        try (JarFile jarFile = new JarFile(jarPath)) {
            Enumeration<JarEntry> entries = jarFile.entries();

            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String entryName = entry.getName();

                // 只处理.class文件
                if (classFilePattern.matcher(entryName).matches() &&
                    !entryName.contains("$") && // 排除内部类
                    !entryName.startsWith("META-INF/")) {

                    // 转换文件路径为类名
                    String className = entryName
                        .replace('/', '.')
                        .replace('\\', '.')
                        .replaceAll("\\.class$", "");

                    classToJarMap.put(className, jarPath);
                }
            }

        } catch (IOException e) {
            logger.warn("无法读取jar包: {}, 错误: {}", jarPath, e.getMessage());
        }
    }

    /**
     * 获取指定类的jar包路径
     */
    public String findJarForClass(String className, Map<String, String> classIndex) {
        return classIndex.get(className);
    }

    /**
     * 检查jar包是否包含指定类
     */
    public boolean jarContainsClass(String jarPath, String className) {
        try (JarFile jarFile = new JarFile(jarPath)) {
            String classFilePath = className.replace('.', '/') + ".class";
            return jarFile.getJarEntry(classFilePath) != null;
        } catch (IOException e) {
            logger.warn("检查jar包失败: {}", jarPath, e);
            return false;
        }
    }

    /**
     * 获取jar包中的所有类名
     */
    public List<String> getClassesInJar(String jarPath) {
        List<String> classes = new ArrayList<>();

        try (JarFile jarFile = new JarFile(jarPath)) {
            Enumeration<JarEntry> entries = jarFile.entries();

            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String entryName = entry.getName();

                if (classFilePattern.matcher(entryName).matches() &&
                    !entryName.contains("$") &&
                    !entryName.startsWith("META-INF/")) {

                    String className = entryName
                        .replace('/', '.')
                        .replace('\\', '.')
                        .replaceAll("\\.class$", "");

                    classes.add(className);
                }
            }

        } catch (IOException e) {
            logger.warn("读取jar包类列表失败: {}", jarPath, e);
        }

        return classes;
    }
}
