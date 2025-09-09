# Java类分析MCP工具

让你的大模型读懂二方包！通过反编译技术为AI编程助手提供Java类分析能力。

![Java](https://img.shields.io/badge/Java-11+-orange.svg)
![Maven](https://img.shields.io/badge/Maven-3.6+-blue.svg)
![MCP](https://img.shields.io/badge/MCP-2024--11--05-green.svg)
![License](https://img.shields.io/badge/License-MIT-yellow.svg)

## 🚀 功能特性

- **智能索引**：自动扫描Maven项目依赖，建立完整的类索引
- **实时反编译**：使用CFR反编译器，将字节码转换为可读的Java源码
- **高效缓存**：多层缓存机制，大幅提升分析性能
- **MCP协议**：完美兼容Claude、Cursor等主流AI工具
- **详细分析**：提供类结构、方法签名、继承关系等完整信息

## 📦 安装

### 自动安装（推荐）

```bash
# 克隆项目
git clone https://github.com/your-repo/java-class-analysis-mcp.git
cd java-class-analysis-mcp

# 运行安装脚本
chmod +x tools/setup.sh
./tools/setup.sh
```

### 手动安装

1. **环境要求**：
   - Java 11+
   - Maven 3.6+

2. **编译项目**：
   ```bash
   mvn clean package -DskipTests
   ```

3. **创建目录**：
   ```bash
   mkdir -p ~/.mcp-analyzer/{cache,logs,config}
   ```

4. **配置启动脚本**：
   ```bash
   cp target/java-class-analysis-mcp-1.0.0.jar ~/.mcp-analyzer/
   # 创建启动脚本...
   ```

## 🎯 快速开始

### 1. 初始化Java项目

为现有Java项目添加MCP支持：

```bash
# 为项目添加MCP配置
./tools/init-project.sh /path/to/your/java/project

# 或者使用详细模式
./tools/init-project.sh --verbose --force ~/my-java-project
```

### 2. 启动MCP服务器

```bash
# 方式1：使用项目启动脚本
cd /path/to/your/java/project
./start-mcp-analyzer.sh

# 方式2：直接使用全局脚本
~/.mcp-analyzer/java-class-analyzer.sh /path/to/your/java/project
```

### 3. 在AI工具中配置

#### Cursor配置

在Cursor设置中添加MCP服务器：

```json
{
  "mcpServers": {
    "java-class-analyzer": {
      "command": "/Users/yourname/.mcp-analyzer/java-class-analyzer.sh",
      "args": ["/path/to/your/java/project"]
    }
  }
}
```

#### Claude Desktop配置

```json
{
  "mcpServers": {
    "java-class-analyzer": {
      "command": "/Users/yourname/.mcp-analyzer/java-class-analyzer.sh",
      "args": ["/path/to/your/java/project"],
      "env": {}
    }
  }
}
```

## 🔧 使用方法

### 工具列表

#### 1. java_class_indexer
初始化项目类索引：

```json
{
  "name": "java_class_indexer",
  "arguments": {
    "action": "init"
  }
}
```

#### 2. java_class_analyzer
分析指定Java类：

```json
{
  "name": "java_class_analyzer",
  "arguments": {
    "className": "com.example.service.UserService"
  }
}
```

### 使用流程

1. **首次使用**：运行`java_class_indexer`建立索引
2. **分析类**：使用`java_class_analyzer`获取类详情
3. **代码生成**：AI根据分析结果生成准确的调用代码

### 示例对话

```
用户: 请帮我分析一下UserService类的queryUser方法

AI: 我来为您分析UserService类。首先让我初始化类索引。

[调用 java_class_indexer]

现在让我分析UserService类：

[调用 java_class_analyzer，参数：com.example.service.UserService]

根据分析结果，UserService类包含以下关键方法：

- queryUser(Long userId): User
  - 参数：userId (Long类型)
  - 返回：User对象
  - 异常：可能抛出UserNotFoundException

调用示例：
```java
UserService userService = ...; // 依赖注入
User user = userService.queryUser(123L);
```
```

## ⚙️ 配置说明

### 全局配置文件

位置：`~/.mcp-analyzer/config.yml`

```yaml
# 缓存配置
cache:
  enabled: true
  directory: ~/.mcp-analyzer/cache
  memory:
    maxSize: 10000
    expireAfterWrite: 2h
  disk:
    enabled: true

# 反编译器配置
decompiler:
  engine: cfr
  options:
    comments: true
    showVersion: false
    recover: true

# 索引器配置
indexer:
  excludeTestJars: true
  excludeSourceJars: true
  excludeJavadocJars: true

# 服务器配置
server:
  logLevel: INFO
  maxRequestSize: 10MB
```

### 项目配置文件

位置：`<项目目录>/.mcp-analyzer/config.yml`

项目配置会覆盖全局配置，支持更精细的控制。

## 🏗️ 架构设计

```
┌─────────────────┐    ┌──────────────────┐    ┌─────────────────┐
│   AI工具        │    │   MCP服务器      │    │  Java类分析器   │
│  (Cursor/Claude)│◄──►│  (JSON-RPC)     │◄──►│  (核心引擎)     │
└─────────────────┘    └──────────────────┘    └─────────────────┘
                                                        │
                       ┌────────────────────────────────┼────────────────────────────────┐
                       │                                │                                │
                  ┌─────▼─────┐                  ┌─────▼─────┐                  ┌─────▼─────┐
                  │依赖扫描器 │                  │反编译引擎 │                  │缓存管理器 │
                  │(Maven)    │                  │(CFR)      │                  │(多层缓存) │
                  └───────────┘                  └───────────┘                  └───────────┘
```

### 核心组件

- **MCP服务器**：实现MCP协议，处理AI工具请求
- **Java类分析器**：核心分析引擎，协调各个组件
- **依赖扫描器**：扫描Maven项目，建立类索引
- **反编译引擎**：将字节码转换为Java源码
- **缓存管理器**：多层缓存，提升性能

## 📊 性能优化

### 缓存策略

- **内存缓存**：快速访问最近使用的类
- **磁盘缓存**：持久化存储反编译结果
- **索引缓存**：缓存类到jar包的映射关系

### 配置建议

**小项目（< 50个依赖）**：
```yaml
cache:
  memory:
    maxSize: 5000
```

**大项目（> 200个依赖）**：
```yaml
cache:
  memory:
    maxSize: 20000
  disk:
    enabled: true
```

## 🐛 故障排除

### 常见问题

#### 1. 找不到Java或Maven
```bash
# 检查Java版本
java -version

# 检查Maven版本
mvn -version
```

#### 2. 类索引初始化失败
```bash
# 检查项目是否为Maven项目
ls pom.xml

# 手动运行Maven依赖下载
mvn dependency:resolve
```

#### 3. 反编译失败
```bash
# 检查jar包是否存在
ls ~/.m2/repository/

# 查看详细日志
tail -f ~/.mcp-analyzer/logs/java-class-analyzer.log
```

#### 4. MCP连接问题
- 检查AI工具的MCP配置
- 确认服务器路径正确
- 检查端口是否被占用

### 日志查看

```bash
# 实时查看日志
tail -f ~/.mcp-analyzer/logs/java-class-analyzer.log

# 查看缓存统计
ls -la ~/.mcp-analyzer/cache/
```

## 🔄 更新升级

```bash
# 拉取最新代码
git pull origin main

# 重新编译安装
./tools/setup.sh
```

## 🤝 贡献指南

欢迎贡献代码！请遵循以下步骤：

1. Fork本项目
2. 创建特性分支：`git checkout -b feature/amazing-feature`
3. 提交更改：`git commit -m 'Add amazing feature'`
4. 推送分支：`git push origin feature/amazing-feature`
5. 提交Pull Request

### 开发环境设置

```bash
# 克隆开发版本
git clone https://github.com/your-repo/java-class-analysis-mcp.git
cd java-class-analysis-mcp

# 安装开发依赖
mvn clean install

# 运行测试
mvn test
```

## 📜 许可证

本项目基于MIT许可证开源 - 查看[LICENSE](LICENSE)文件了解详情。

## 🙏 致谢

- [CFR](https://github.com/leibnitz27/cfr) - 优秀的Java反编译器
- [Caffeine](https://github.com/ben-manes/caffeine) - 高性能缓存库
- [Jackson](https://github.com/FasterXML/jackson) - JSON处理库
- [SLF4J](https://github.com/qos-ch/slf4j) - 日志框架

## 📞 支持

- 📧 邮件：support@example.com
- 🐛 Bug报告：[GitHub Issues](https://github.com/your-repo/java-class-analysis-mcp/issues)
- 💬 讨论：[GitHub Discussions](https://github.com/your-repo/java-class-analysis-mcp/discussions)

---

**让AI真正理解你的Java项目！** 🚀
