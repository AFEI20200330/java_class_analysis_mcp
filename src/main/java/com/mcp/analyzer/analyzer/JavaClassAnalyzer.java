package com.mcp.analyzer.analyzer;

import com.mcp.analyzer.cache.CacheManager;
import com.mcp.analyzer.decompiler.CfrDecompiler;
import com.mcp.analyzer.decompiler.DecompilerEngine;
import com.mcp.analyzer.indexer.DependencyScanner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Java类分析器
 * 核心分析组件，提供类信息解析、方法签名提取等功能
 */
public class JavaClassAnalyzer {
    private static final Logger logger = LoggerFactory.getLogger(JavaClassAnalyzer.class);

    private final DependencyScanner dependencyScanner;
    private final DecompilerEngine decompilerEngine;
    private final CacheManager cacheManager;

    // 类索引：类名 -> jar包路径
    private Map<String, String> classIndex;
    private boolean indexInitialized = false;

    // 正则表达式用于解析代码结构
    private static final Pattern CLASS_PATTERN = Pattern.compile(
        "(?:public\\s+|private\\s+|protected\\s+)?(?:abstract\\s+|final\\s+)?(?:class|interface|enum)\\s+(\\w+)"
    );

    private static final Pattern METHOD_PATTERN = Pattern.compile(
        "((?:public|private|protected|static|final|abstract|synchronized|native|strictfp)\\s+)*" +
        "([\\w<>\\[\\]\\s,\\.]+)\\s+" +  // 返回类型
        "(\\w+)\\s*" +                    // 方法名
        "\\(([^)]*)\\)" +                // 参数列表
        "(?:\\s+throws\\s+([\\w\\s,\\.]+))?"  // 异常列表
    );

    private static final Pattern FIELD_PATTERN = Pattern.compile(
        "((?:public|private|protected|static|final|volatile|transient)\\s+)*" +
        "([\\w<>\\[\\]\\s,\\.]+)\\s+" +  // 字段类型
        "(\\w+)(?:\\s*=\\s*[^;]+)?;"     // 字段名和可能的初始值
    );

    public JavaClassAnalyzer(String projectPath) {
        this.dependencyScanner = new DependencyScanner(projectPath);
        this.decompilerEngine = new CfrDecompiler();
        this.cacheManager = new CacheManager();

        logger.info("Java类分析器初始化完成，项目路径: {}", projectPath);
    }

    public JavaClassAnalyzer(String projectPath, CacheManager customCacheManager) {
        this.dependencyScanner = new DependencyScanner(projectPath);
        this.decompilerEngine = new CfrDecompiler();
        this.cacheManager = customCacheManager;

        logger.info("Java类分析器初始化完成，使用自定义缓存管理器");
    }

    /**
     * 初始化项目索引
     * 扫描所有依赖jar包，建立类名到jar包的映射
     */
    public synchronized void initializeIndex() {
        if (indexInitialized) {
            logger.info("类索引已经初始化过了");
            return;
        }

        logger.info("开始初始化类索引...");
        long startTime = System.currentTimeMillis();

        try {
            // 扫描依赖获取类索引
            classIndex = dependencyScanner.scanDependencies();

            // 缓存索引结果
            cacheManager.putAllClassIndex(classIndex);

            indexInitialized = true;
            long duration = System.currentTimeMillis() - startTime;

            logger.info("类索引初始化完成，共索引 {} 个类，耗时 {} ms",
                       classIndex.size(), duration);

        } catch (Exception e) {
            logger.error("类索引初始化失败", e);
            throw new RuntimeException("类索引初始化失败", e);
        }
    }

    /**
     * 分析指定类的详细信息
     *
     * @param className 要分析的类全名
     * @return 类信息，如果类不存在或分析失败返回null
     */
    public ClassInfo analyzeClass(String className) {
        logger.debug("开始分析类: {}", className);

        // 确保索引已初始化
        if (!indexInitialized) {
            initializeIndex();
        }

        // 先从缓存获取
        ClassInfo cachedInfo = cacheManager.getClassInfo(className);
        if (cachedInfo != null) {
            logger.debug("从缓存获取类信息: {}", className);
            return cachedInfo;
        }

        try {
            // 查找类的jar包路径
            String jarPath = findJarForClass(className);
            if (jarPath == null) {
                logger.warn("未找到类 {} 的jar包", className);
                return null;
            }

            // 反编译获取源码
            String sourceCode = decompileClass(className, jarPath);
            if (sourceCode == null) {
                logger.warn("反编译类 {} 失败", className);
                return null;
            }

            // 解析源码生成类信息
            ClassInfo classInfo = parseSourceCode(className, jarPath, sourceCode);

            // 缓存结果
            if (classInfo != null) {
                cacheManager.putClassInfo(className, classInfo);
                cacheManager.putSourceCode(className, sourceCode);
            }

            logger.debug("类分析完成: {}", className);
            return classInfo;

        } catch (Exception e) {
            logger.error("分析类失败: {}", className, e);
            return null;
        }
    }

    /**
     * 批量分析多个类
     *
     * @param classNames 要分析的类名列表
     * @return 类信息映射表
     */
    public Map<String, ClassInfo> analyzeClasses(List<String> classNames) {
        logger.info("开始批量分析 {} 个类", classNames.size());

        Map<String, ClassInfo> results = new HashMap<>();

        for (String className : classNames) {
            ClassInfo classInfo = analyzeClass(className);
            if (classInfo != null) {
                results.put(className, classInfo);
            }
        }

        logger.info("批量分析完成，成功分析 {} 个类", results.size());
        return results;
    }

    /**
     * 查找类的jar包路径
     */
    private String findJarForClass(String className) {
        // 先从缓存查找
        String jarPath = cacheManager.getClassIndex(className);
        if (jarPath != null) {
            return jarPath;
        }

        // 从索引查找
        if (classIndex != null) {
            jarPath = classIndex.get(className);
            if (jarPath != null) {
                cacheManager.putClassIndex(className, jarPath);
                return jarPath;
            }
        }

        // 尝试直接使用依赖扫描器查找
        if (classIndex != null) {
            return dependencyScanner.findJarForClass(className, classIndex);
        }

        return null;
    }

    /**
     * 反编译类获取源码
     */
    private String decompileClass(String className, String jarPath) {
        // 先从缓存获取
        String cachedSourceCode = cacheManager.getSourceCode(className);
        if (cachedSourceCode != null) {
            return cachedSourceCode;
        }

        // 执行反编译
        try {
            String sourceCode = decompilerEngine.decompileClass(jarPath, className);
            if (sourceCode != null) {
                cacheManager.putSourceCode(className, sourceCode);
            }
            return sourceCode;
        } catch (DecompilerEngine.DecompilerException e) {
            logger.error("反编译失败: {} from {}", className, jarPath, e);
            return null;
        }
    }

    /**
     * 解析源码生成类信息
     */
    private ClassInfo parseSourceCode(String className, String jarPath, String sourceCode) {
        ClassInfo classInfo = new ClassInfo(className, jarPath);
        classInfo.setSourceCode(sourceCode);
        classInfo.setLastModified(System.currentTimeMillis());

        try {
            // 解析类声明
            parseClassDeclaration(sourceCode, classInfo);

            // 解析方法
            List<MethodInfo> methods = parseMethods(sourceCode);
            classInfo.setMethods(methods);

            // 解析字段
            List<String> fields = parseFields(sourceCode);
            classInfo.setFields(fields);

            // 解析导入语句
            List<String> imports = parseImports(sourceCode);
            classInfo.setImports(imports);

            logger.debug("源码解析完成: {}, 方法数: {}, 字段数: {}",
                        className, methods.size(), fields.size());

        } catch (Exception e) {
            logger.error("解析源码失败: {}", className, e);
        }

        return classInfo;
    }

    /**
     * 解析类声明信息
     */
    private void parseClassDeclaration(String sourceCode, ClassInfo classInfo) {
        Matcher classMatcher = CLASS_PATTERN.matcher(sourceCode);
        if (classMatcher.find()) {
            // 确定类类型
            String declaration = classMatcher.group(0);
            if (declaration.contains("interface")) {
                classInfo.setClassType("interface");
            } else if (declaration.contains("enum")) {
                classInfo.setClassType("enum");
            } else if (declaration.contains("@interface")) {
                classInfo.setClassType("annotation");
            } else {
                classInfo.setClassType("class");
            }
        }

        // 解析继承关系（简化实现）
        if (sourceCode.contains("extends")) {
            int extendsIndex = sourceCode.indexOf("extends");
            int implementsIndex = sourceCode.indexOf("implements", extendsIndex);
            int braceIndex = sourceCode.indexOf("{", extendsIndex);

            int endIndex = Math.min(
                implementsIndex > 0 ? implementsIndex : Integer.MAX_VALUE,
                braceIndex > 0 ? braceIndex : Integer.MAX_VALUE
            );

            if (endIndex != Integer.MAX_VALUE) {
                String superClassPart = sourceCode.substring(extendsIndex + 7, endIndex).trim();
                classInfo.setSuperClass(superClassPart);
            }
        }

        // 解析实现的接口（简化实现）
        if (sourceCode.contains("implements")) {
            int implementsIndex = sourceCode.indexOf("implements");
            int braceIndex = sourceCode.indexOf("{", implementsIndex);

            if (braceIndex > implementsIndex) {
                String interfacesPart = sourceCode.substring(implementsIndex + 10, braceIndex).trim();
                List<String> interfaces = Arrays.asList(interfacesPart.split("\\s*,\\s*"));
                classInfo.setInterfaces(interfaces);
            }
        }
    }

    /**
     * 解析方法信息
     */
    private List<MethodInfo> parseMethods(String sourceCode) {
        List<MethodInfo> methods = new ArrayList<>();

        Matcher methodMatcher = METHOD_PATTERN.matcher(sourceCode);
        while (methodMatcher.find()) {
            try {
                String modifiers = methodMatcher.group(1);
                String returnType = methodMatcher.group(2);
                String methodName = methodMatcher.group(3);
                String parameters = methodMatcher.group(4);
                String exceptions = methodMatcher.group(5);

                // 跳过类名（构造函数可能匹配）
                if (returnType == null || returnType.trim().isEmpty()) {
                    continue;
                }

                MethodInfo methodInfo = new MethodInfo(methodName, returnType.trim());

                if (modifiers != null) {
                    methodInfo.setModifiers(modifiers.trim());
                    methodInfo.setStatic(modifiers.contains("static"));
                    methodInfo.setAbstract(modifiers.contains("abstract"));
                }

                // 解析参数
                if (parameters != null && !parameters.trim().isEmpty()) {
                    List<MethodInfo.ParameterInfo> paramList = parseParameters(parameters);
                    methodInfo.setParameters(paramList);
                }

                // 解析异常
                if (exceptions != null && !exceptions.trim().isEmpty()) {
                    List<String> exceptionList = Arrays.asList(exceptions.split("\\s*,\\s*"));
                    methodInfo.setExceptions(exceptionList);
                }

                // 生成完整签名
                methodInfo.setSignature(methodInfo.toString());

                methods.add(methodInfo);

            } catch (Exception e) {
                logger.debug("解析方法失败: {}", methodMatcher.group(0), e);
            }
        }

        return methods;
    }

    /**
     * 解析方法参数
     */
    private List<MethodInfo.ParameterInfo> parseParameters(String parametersStr) {
        List<MethodInfo.ParameterInfo> parameters = new ArrayList<>();

        if (parametersStr == null || parametersStr.trim().isEmpty()) {
            return parameters;
        }

        String[] paramParts = parametersStr.split(",");
        for (String paramPart : paramParts) {
            paramPart = paramPart.trim();
            if (paramPart.isEmpty()) continue;

            // 简单解析：最后一个词是参数名，前面的是类型
            String[] parts = paramPart.split("\\s+");
            if (parts.length >= 2) {
                String type = String.join(" ", Arrays.copyOf(parts, parts.length - 1));
                String name = parts[parts.length - 1];

                parameters.add(new MethodInfo.ParameterInfo(name, type));
            }
        }

        return parameters;
    }

    /**
     * 解析字段信息
     */
    private List<String> parseFields(String sourceCode) {
        List<String> fields = new ArrayList<>();

        Matcher fieldMatcher = FIELD_PATTERN.matcher(sourceCode);
        while (fieldMatcher.find()) {
            try {
                String modifiers = fieldMatcher.group(1);
                String type = fieldMatcher.group(2);
                String name = fieldMatcher.group(3);

                StringBuilder fieldDecl = new StringBuilder();
                if (modifiers != null) {
                    fieldDecl.append(modifiers.trim()).append(" ");
                }
                fieldDecl.append(type.trim()).append(" ").append(name);

                fields.add(fieldDecl.toString());

            } catch (Exception e) {
                logger.debug("解析字段失败: {}", fieldMatcher.group(0), e);
            }
        }

        return fields;
    }

    /**
     * 解析导入语句
     */
    private List<String> parseImports(String sourceCode) {
        List<String> imports = new ArrayList<>();

        Pattern importPattern = Pattern.compile("import\\s+(?:static\\s+)?([\\w\\.\\*]+);");
        Matcher importMatcher = importPattern.matcher(sourceCode);

        while (importMatcher.find()) {
            imports.add(importMatcher.group(1));
        }

        return imports;
    }

    /**
     * 获取分析器状态信息
     */
    public Map<String, Object> getAnalyzerStatus() {
        Map<String, Object> status = new HashMap<>();

        status.put("indexInitialized", indexInitialized);
        status.put("totalIndexedClasses", classIndex != null ? classIndex.size() : 0);
        status.put("decompilerAvailable", decompilerEngine.isAvailable());
        status.put("decompilerName", decompilerEngine.getName());
        status.put("cacheStats", cacheManager.getCacheStats());

        return status;
    }

    /**
     * 清理资源
     */
    public void cleanup() {
        cacheManager.clearCache();
        logger.info("Java类分析器资源清理完成");
    }
}
