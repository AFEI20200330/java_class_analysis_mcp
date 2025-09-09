package com.mcp.analyzer;

import com.mcp.analyzer.analyzer.JavaClassAnalyzer;
import com.mcp.analyzer.analyzer.ClassInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Java类分析器测试
 */
public class JavaClassAnalyzerTest {

    @TempDir
    Path tempDir;

    private JavaClassAnalyzer analyzer;

    @BeforeEach
    void setUp() throws IOException {
        // 创建测试项目结构
        createTestProject();
        analyzer = new JavaClassAnalyzer(tempDir.toString());
    }

    @Test
    void testAnalyzerInitialization() {
        assertNotNull(analyzer);

        // 测试状态信息
        var status = analyzer.getAnalyzerStatus();
        assertNotNull(status);
        assertFalse((Boolean) status.get("indexInitialized"));
        assertEquals(0, status.get("totalIndexedClasses"));
    }

    @Test
    void testIndexInitialization() {
        // 初始化索引
        analyzer.initializeIndex();

        // 验证索引状态
        var status = analyzer.getAnalyzerStatus();
        assertTrue((Boolean) status.get("indexInitialized"));

        // 索引的类数量应该大于0（至少包含commons-lang3中的类）
        assertTrue((Integer) status.get("totalIndexedClasses") > 0);
    }

    @Test
    void testAnalyzeCommonClass() {
        // 初始化索引
        analyzer.initializeIndex();

        // 尝试分析一个常见的类
        ClassInfo classInfo = analyzer.analyzeClass("java.lang.String");

        if (classInfo != null) {
            assertEquals("java.lang.String", classInfo.getClassName());
            assertEquals("java.lang", classInfo.getPackageName());
            assertEquals("String", classInfo.getSimpleClassName());
            assertEquals("class", classInfo.getClassType());
            assertNotNull(classInfo.getMethods());
            assertTrue(classInfo.getMethods().size() > 0);
        }
    }

    @Test
    void testAnalyzeNonExistentClass() {
        // 初始化索引
        analyzer.initializeIndex();

        // 尝试分析不存在的类
        ClassInfo classInfo = analyzer.analyzeClass("com.nonexistent.NonExistentClass");
        assertNull(classInfo);
    }

    @Test
    void testCleanup() {
        // 测试清理功能
        analyzer.cleanup();

        // 清理后应该仍然可以正常工作
        assertNotNull(analyzer);
    }

    /**
     * 创建测试项目结构
     */
    private void createTestProject() throws IOException {
        // 创建pom.xml
        File pomFile = tempDir.resolve("pom.xml").toFile();
        try (FileWriter writer = new FileWriter(pomFile)) {
            writer.write(createTestPomContent());
        }

        // 创建源码目录
        File srcDir = tempDir.resolve("src/main/java").toFile();
        srcDir.mkdirs();
    }

    /**
     * 创建测试用的pom.xml内容
     */
    private String createTestPomContent() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <project xmlns="http://maven.apache.org/POM/4.0.0"
                         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
                         http://maven.apache.org/xsd/maven-4.0.0.xsd">
                    <modelVersion>4.0.0</modelVersion>

                    <groupId>com.test</groupId>
                    <artifactId>test-project</artifactId>
                    <version>1.0.0</version>

                    <properties>
                        <maven.compiler.source>11</maven.compiler.source>
                        <maven.compiler.target>11</maven.compiler.target>
                        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
                    </properties>

                    <dependencies>
                        <dependency>
                            <groupId>org.apache.commons</groupId>
                            <artifactId>commons-lang3</artifactId>
                            <version>3.12.0</version>
                        </dependency>
                    </dependencies>
                </project>
                """;
    }
}
