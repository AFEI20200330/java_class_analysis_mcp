package com.mcp.analyzer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mcp.analyzer.analyzer.ClassInfo;
import com.mcp.analyzer.analyzer.JavaClassAnalyzer;
import com.mcp.analyzer.analyzer.MethodInfo;
import com.mcp.analyzer.config.McpConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.util.List;
import java.util.Map;

/**
 * MCP服务器主类
 * 实现MCP协议，为AI工具提供Java类分析服务
 */
public class McpServer {
    private static final Logger logger = LoggerFactory.getLogger(McpServer.class);

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final JavaClassAnalyzer analyzer;
    private final McpConfig config;

    // MCP协议版本
    private static final String MCP_VERSION = "2024-11-05";
    private static final String SERVER_NAME = "java-class-analyzer";
    private static final String SERVER_VERSION = "1.0.0";

    public McpServer(String projectPath) {
        this.config = new McpConfig(projectPath);
        this.analyzer = new JavaClassAnalyzer(projectPath);

        logger.info("MCP服务器初始化完成，项目路径: {}", projectPath);
    }

    /**
     * 启动MCP服务器，监听标准输入输出
     */
    public void start() {
        logger.info("启动MCP服务器...");

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
            String line;
            while ((line = reader.readLine()) != null) {
                try {
                    processRequest(line);
                } catch (Exception e) {
                    logger.error("处理请求失败: {}", line, e);
                    sendErrorResponse(null, -1, "Internal error: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            logger.error("读取输入失败", e);
        }

        logger.info("MCP服务器已停止");
    }

    /**
     * 处理单个MCP请求
     */
    private void processRequest(String requestLine) throws IOException {
        if (requestLine.trim().isEmpty()) {
            return;
        }

        logger.debug("收到请求: {}", requestLine);

        JsonNode request = objectMapper.readTree(requestLine);

        String method = request.path("method").asText();
        JsonNode params = request.path("params");
        JsonNode id = request.path("id");

        switch (method) {
            case "initialize":
                handleInitialize(id, params);
                break;
            case "tools/list":
                handleToolsList(id);
                break;
            case "tools/call":
                handleToolsCall(id, params);
                break;
            case "notifications/initialized":
                handleInitialized();
                break;
            default:
                sendErrorResponse(id, -32601, "Method not found: " + method);
                break;
        }
    }

    /**
     * 处理初始化请求
     */
    private void handleInitialize(JsonNode id, JsonNode params) throws IOException {
        logger.info("处理初始化请求");

        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        response.set("id", id);

        ObjectNode result = objectMapper.createObjectNode();
        result.put("protocolVersion", MCP_VERSION);

        ObjectNode serverInfo = objectMapper.createObjectNode();
        serverInfo.put("name", SERVER_NAME);
        serverInfo.put("version", SERVER_VERSION);
        result.set("serverInfo", serverInfo);

        ObjectNode capabilities = objectMapper.createObjectNode();
        ObjectNode tools = objectMapper.createObjectNode();
        tools.put("listChanged", false);
        capabilities.set("tools", tools);
        result.set("capabilities", capabilities);

        response.set("result", result);

        sendResponse(response);
        logger.info("初始化完成");
    }

    /**
     * 处理工具列表请求
     */
    private void handleToolsList(JsonNode id) throws IOException {
        logger.debug("处理工具列表请求");

        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        response.set("id", id);

        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode tools = objectMapper.createArrayNode();

        // Java类索引工具
        ObjectNode indexTool = objectMapper.createObjectNode();
        indexTool.put("name", "java_class_indexer");
        indexTool.put("description", "初始化Java类索引，扫描项目依赖建立类映射");
        ObjectNode indexSchema = objectMapper.createObjectNode();
        indexSchema.put("type", "object");
        ObjectNode indexProperties = objectMapper.createObjectNode();
        ObjectNode actionProp = objectMapper.createObjectNode();
        actionProp.put("type", "string");
        actionProp.put("enum", objectMapper.createArrayNode().add("init"));
        actionProp.put("description", "执行的操作");
        indexProperties.set("action", actionProp);
        indexSchema.set("properties", indexProperties);
        indexSchema.put("required", objectMapper.createArrayNode().add("action"));
        indexTool.set("inputSchema", indexSchema);
        tools.add(indexTool);

        // Java类分析工具
        ObjectNode analyzerTool = objectMapper.createObjectNode();
        analyzerTool.put("name", "java_class_analyzer");
        analyzerTool.put("description", "分析指定Java类的详细信息，包括方法、字段、继承关系等");
        ObjectNode analyzerSchema = objectMapper.createObjectNode();
        analyzerSchema.put("type", "object");
        ObjectNode analyzerProperties = objectMapper.createObjectNode();
        ObjectNode classNameProp = objectMapper.createObjectNode();
        classNameProp.put("type", "string");
        classNameProp.put("description", "要分析的Java类的全限定名");
        analyzerProperties.set("className", classNameProp);
        analyzerSchema.set("properties", analyzerProperties);
        analyzerSchema.put("required", objectMapper.createArrayNode().add("className"));
        analyzerTool.set("inputSchema", analyzerSchema);
        tools.add(analyzerTool);

        result.set("tools", tools);
        response.set("result", result);

        sendResponse(response);
        logger.debug("工具列表已发送");
    }

    /**
     * 处理工具调用请求
     */
    private void handleToolsCall(JsonNode id, JsonNode params) throws IOException {
        String toolName = params.path("name").asText();
        JsonNode arguments = params.path("arguments");

        logger.info("处理工具调用: {}", toolName);

        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        response.set("id", id);

        try {
            ObjectNode result = null;

            switch (toolName) {
                case "java_class_indexer":
                    result = handleJavaClassIndexer(arguments);
                    break;
                case "java_class_analyzer":
                    result = handleJavaClassAnalyzer(arguments);
                    break;
                default:
                    sendErrorResponse(id, -32602, "Unknown tool: " + toolName);
                    return;
            }

            response.set("result", result);
            sendResponse(response);

        } catch (Exception e) {
            logger.error("工具调用失败: {}", toolName, e);
            sendErrorResponse(id, -1, "Tool execution failed: " + e.getMessage());
        }
    }

    /**
     * 处理Java类索引工具调用
     */
    private ObjectNode handleJavaClassIndexer(JsonNode arguments) {
        String action = arguments.path("action").asText();

        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode content = objectMapper.createArrayNode();

        if ("init".equals(action)) {
            try {
                logger.info("开始初始化Java类索引");
                analyzer.initializeIndex();

                Map<String, Object> status = analyzer.getAnalyzerStatus();

                ObjectNode textContent = objectMapper.createObjectNode();
                textContent.put("type", "text");
                textContent.put("text", String.format(
                    "Java类索引初始化成功！\n\n" +
                    "📊 索引统计:\n" +
                    "- 已索引类数量: %d\n" +
                    "- 反编译器状态: %s (%s)\n" +
                    "- 索引初始化: %s\n\n" +
                    "✅ 现在可以使用 java_class_analyzer 工具分析具体的类了！",
                    status.get("totalIndexedClasses"),
                    status.get("decompilerAvailable"),
                    status.get("decompilerName"),
                    status.get("indexInitialized")
                ));
                content.add(textContent);

            } catch (Exception e) {
                ObjectNode errorContent = objectMapper.createObjectNode();
                errorContent.put("type", "text");
                errorContent.put("text", "❌ Java类索引初始化失败: " + e.getMessage());
                content.add(errorContent);
            }
        } else {
            ObjectNode errorContent = objectMapper.createObjectNode();
            errorContent.put("type", "text");
            errorContent.put("text", "❌ 不支持的操作: " + action);
            content.add(errorContent);
        }

        result.set("content", content);
        return result;
    }

    /**
     * 处理Java类分析工具调用
     */
    private ObjectNode handleJavaClassAnalyzer(JsonNode arguments) {
        String className = arguments.path("className").asText();

        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode content = objectMapper.createArrayNode();

        try {
            logger.info("开始分析Java类: {}", className);
            ClassInfo classInfo = analyzer.analyzeClass(className);

            if (classInfo != null) {
                ObjectNode textContent = objectMapper.createObjectNode();
                textContent.put("type", "text");
                textContent.put("text", formatClassInfo(classInfo));
                content.add(textContent);

                logger.info("Java类分析完成: {}", className);
            } else {
                ObjectNode errorContent = objectMapper.createObjectNode();
                errorContent.put("type", "text");
                errorContent.put("text", "❌ 未找到类: " + className + "\n\n" +
                    "可能的原因:\n" +
                    "1. 类名拼写错误\n" +
                    "2. 类不在项目依赖中\n" +
                    "3. 需要先运行 java_class_indexer 初始化索引");
                content.add(errorContent);
            }

        } catch (Exception e) {
            ObjectNode errorContent = objectMapper.createObjectNode();
            errorContent.put("type", "text");
            errorContent.put("text", "❌ 分析类失败: " + className + "\n错误: " + e.getMessage());
            content.add(errorContent);
        }

        result.set("content", content);
        return result;
    }

    /**
     * 格式化类信息为可读文本
     */
    private String formatClassInfo(ClassInfo classInfo) {
        StringBuilder sb = new StringBuilder();

        sb.append("# ").append(classInfo.getClassName()).append("\n\n");

        // 基本信息
        sb.append("## 📋 基本信息\n");
        sb.append("- **类型**: ").append(classInfo.getClassType()).append("\n");
        sb.append("- **包名**: ").append(classInfo.getPackageName()).append("\n");
        sb.append("- **简单名**: ").append(classInfo.getSimpleClassName()).append("\n");
        sb.append("- **所在JAR**: ").append(classInfo.getJarPath()).append("\n");

        if (classInfo.getSuperClass() != null) {
            sb.append("- **父类**: ").append(classInfo.getSuperClass()).append("\n");
        }

        if (classInfo.getInterfaces() != null && !classInfo.getInterfaces().isEmpty()) {
            sb.append("- **实现接口**: ").append(String.join(", ", classInfo.getInterfaces())).append("\n");
        }

        sb.append("\n");

        // 方法信息
        if (classInfo.getMethods() != null && !classInfo.getMethods().isEmpty()) {
            sb.append("## 🔧 方法列表 (").append(classInfo.getMethods().size()).append("个)\n\n");

            for (MethodInfo method : classInfo.getMethods()) {
                sb.append("### ").append(method.getMethodName()).append("\n");
                sb.append("```java\n");
                sb.append(method.toString()).append("\n");
                sb.append("```\n");

                if (method.getParameters() != null && !method.getParameters().isEmpty()) {
                    sb.append("**参数**:\n");
                    for (MethodInfo.ParameterInfo param : method.getParameters()) {
                        sb.append("- `").append(param.getType()).append(" ").append(param.getName()).append("`\n");
                    }
                }

                if (method.getExceptions() != null && !method.getExceptions().isEmpty()) {
                    sb.append("**异常**: ").append(String.join(", ", method.getExceptions())).append("\n");
                }

                sb.append("\n");
            }
        }

        // 字段信息
        if (classInfo.getFields() != null && !classInfo.getFields().isEmpty()) {
            sb.append("## 📊 字段列表 (").append(classInfo.getFields().size()).append("个)\n\n");
            for (String field : classInfo.getFields()) {
                sb.append("- `").append(field).append("`\n");
            }
            sb.append("\n");
        }

        // 导入语句
        if (classInfo.getImports() != null && !classInfo.getImports().isEmpty()) {
            sb.append("## 📦 导入包 (").append(classInfo.getImports().size()).append("个)\n\n");
            for (String importStr : classInfo.getImports()) {
                sb.append("- ").append(importStr).append("\n");
            }
            sb.append("\n");
        }

        // 完整源码
        if (classInfo.getSourceCode() != null) {
            sb.append("## 📄 完整源码\n\n");
            sb.append("```java\n");
            sb.append(classInfo.getSourceCode());
            sb.append("\n```\n");
        }

        return sb.toString();
    }

    /**
     * 处理已初始化通知
     */
    private void handleInitialized() {
        logger.info("收到已初始化通知");
    }

    /**
     * 发送响应
     */
    private void sendResponse(ObjectNode response) throws IOException {
        String responseStr = objectMapper.writeValueAsString(response);
        System.out.println(responseStr);
        System.out.flush();
        logger.debug("发送响应: {}", responseStr);
    }

    /**
     * 发送错误响应
     */
    private void sendErrorResponse(JsonNode id, int code, String message) {
        try {
            ObjectNode response = objectMapper.createObjectNode();
            response.put("jsonrpc", "2.0");
            response.set("id", id);

            ObjectNode error = objectMapper.createObjectNode();
            error.put("code", code);
            error.put("message", message);
            response.set("error", error);

            sendResponse(response);
        } catch (IOException e) {
            logger.error("发送错误响应失败", e);
        }
    }

    /**
     * 主函数
     */
    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("用法: java -jar java-class-analyzer.jar <项目路径>");
            System.exit(1);
        }

        String projectPath = args[0];

        try {
            McpServer server = new McpServer(projectPath);
            server.start();
        } catch (Exception e) {
            logger.error("启动MCP服务器失败", e);
            System.exit(1);
        }
    }
}
