package com.mcp.analyzer.decompiler;

import org.benf.cfr.reader.api.CfrDriver;
import org.benf.cfr.reader.api.OutputSinkFactory;
import org.benf.cfr.reader.api.SinkReturns;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * CFR反编译器实现
 * 使用CFR库进行Java字节码反编译
 */
public class CfrDecompiler implements DecompilerEngine {
    private static final Logger logger = LoggerFactory.getLogger(CfrDecompiler.class);

    @Override
    public String decompileClass(String jarPath, String className) throws DecompilerException {
        logger.debug("使用CFR反编译类: {} 从jar: {}", className, jarPath);

        try {
            // 验证jar文件和类文件存在
            if (!validateInputs(jarPath, className)) {
                throw new DecompilerException("输入验证失败: jar=" + jarPath + ", class=" + className);
            }

            // 创建输出收集器
            StringOutputSink outputSink = new StringOutputSink();

            // 配置CFR选项
            Map<String, String> options = createCfrOptions();

            // 创建CFR驱动器
            CfrDriver driver = new CfrDriver.Builder()
                .withOptions(options)
                .withOutputSink(outputSink)
                .build();

            // 执行反编译
            List<String> toAnalyse = Arrays.asList(jarPath);
            driver.analyse(toAnalyse);

            // 获取反编译结果
            String decompiledCode = outputSink.getDecompiledCode(className);

            if (decompiledCode == null || decompiledCode.isEmpty()) {
                throw new DecompilerException("反编译结果为空，可能类不存在或反编译失败");
            }

            logger.debug("CFR反编译完成，代码长度: {}", decompiledCode.length());
            return decompiledCode;

        } catch (Exception e) {
            logger.error("CFR反编译失败: {} - {}", className, e.getMessage());
            throw new DecompilerException("CFR反编译失败: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean isAvailable() {
        try {
            // 尝试创建CFR驱动器来检查可用性
            CfrDriver.Builder builder = new CfrDriver.Builder();
            return true;
        } catch (Exception e) {
            logger.warn("CFR反编译器不可用: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public String getName() {
        return "CFR";
    }

    /**
     * 验证输入参数
     */
    private boolean validateInputs(String jarPath, String className) {
        if (jarPath == null || jarPath.isEmpty()) {
            logger.error("jar路径为空");
            return false;
        }

        if (className == null || className.isEmpty()) {
            logger.error("类名为空");
            return false;
        }

        File jarFile = new File(jarPath);
        if (!jarFile.exists() || !jarFile.isFile()) {
            logger.error("jar文件不存在: {}", jarPath);
            return false;
        }

        // 检查jar中是否包含指定类
        try (JarFile jar = new JarFile(jarPath)) {
            String classFilePath = className.replace('.', '/') + ".class";
            JarEntry entry = jar.getJarEntry(classFilePath);
            if (entry == null) {
                logger.error("jar包中不包含类: {} ({})", className, classFilePath);
                return false;
            }
        } catch (IOException e) {
            logger.error("检查jar包失败: {}", jarPath, e);
            return false;
        }

        return true;
    }

    /**
     * 创建CFR配置选项
     */
    private Map<String, String> createCfrOptions() {
        Map<String, String> options = new HashMap<>();

        // 基本选项
        options.put("comments", "true");           // 保留注释
        options.put("showversion", "false");       // 不显示版本信息
        options.put("hideutf", "false");           // 显示UTF字符
        options.put("innerclasses", "true");       // 处理内部类
        options.put("skipbatchinnerclasses", "false"); // 不跳过批量内部类

        // 输出控制
        options.put("outputdir", "");              // 不输出到文件
        options.put("silent", "true");             // 静默模式

        // 代码风格
        options.put("recover", "true");            // 尝试恢复损坏的代码
        options.put("eclipse", "true");            // Eclipse风格的代码
        options.put("override", "true");           // 显示@Override注解
        options.put("showops", "false");           // 不显示操作码

        return options;
    }

    /**
     * 自定义输出收集器
     */
    private static class StringOutputSink implements OutputSinkFactory {
        private final Map<String, String> decompiledClasses = new HashMap<>();

        @Override
        public List<SinkClass> getSupportedSinks(SinkType sinkType, Collection<SinkClass> available) {
            if (sinkType == SinkType.JAVA) {
                return Arrays.asList(SinkClass.STRING, SinkClass.DECOMPILED);
            }
            return Collections.emptyList();
        }

        @Override
        public <T> Sink<T> getSink(SinkType sinkType, SinkClass sinkClass) {
            if (sinkType == SinkType.JAVA && sinkClass == SinkClass.DECOMPILED) {
                return (Sink<T>) new DecompiledSink();
            }
            return null;
        }

        public String getDecompiledCode(String className) {
            // 尝试不同的键格式
            String code = decompiledClasses.get(className);
            if (code != null) {
                return code;
            }

            // 尝试简单类名
            String simpleClassName = className.substring(className.lastIndexOf('.') + 1);
            code = decompiledClasses.get(simpleClassName);
            if (code != null) {
                return code;
            }

            // 尝试找到包含类名的任何结果
            for (Map.Entry<String, String> entry : decompiledClasses.entrySet()) {
                if (entry.getKey().contains(simpleClassName) ||
                    entry.getValue().contains("class " + simpleClassName)) {
                    return entry.getValue();
                }
            }

            logger.warn("未找到类 {} 的反编译结果，可用的键: {}", className, decompiledClasses.keySet());
            return null;
        }

        private class DecompiledSink implements Sink<SinkReturns.Decompiled> {
            @Override
            public void write(SinkReturns.Decompiled decompiled) {
                String className = decompiled.getPackageName() + "." + decompiled.getClassName();
                String javaCode = decompiled.getJava();

                decompiledClasses.put(className, javaCode);
                decompiledClasses.put(decompiled.getClassName(), javaCode);

                logger.debug("收集到反编译结果: {}, 代码长度: {}", className, javaCode.length());
            }
        }
    }
}
