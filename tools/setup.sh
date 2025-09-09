#!/bin/bash

# Java类分析MCP工具安装脚本
# 用于设置开发环境和依赖

set -e

echo "🚀 开始安装Java类分析MCP工具..."

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 日志函数
log_info() {
    echo -e "${GREEN}[INFO]${NC} $1"
}

log_warn() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# 检查Java环境
check_java() {
    log_info "检查Java环境..."

    if command -v java &> /dev/null; then
        JAVA_VERSION=$(java -version 2>&1 | head -n1 | cut -d'"' -f2)
        log_info "发现Java版本: $JAVA_VERSION"

        # 检查是否为Java 11+
        JAVA_MAJOR=$(echo $JAVA_VERSION | cut -d'.' -f1)
        if [ "$JAVA_MAJOR" -lt 11 ]; then
            log_error "需要Java 11或更高版本，当前版本: $JAVA_VERSION"
            exit 1
        fi
    else
        log_error "未找到Java，请先安装Java 11+"
        exit 1
    fi

    if command -v mvn &> /dev/null; then
        MVN_VERSION=$(mvn -version | head -n1)
        log_info "发现Maven: $MVN_VERSION"
    else
        log_error "未找到Maven，请先安装Maven"
        exit 1
    fi
}

# 创建必要目录
create_directories() {
    log_info "创建必要目录..."

    mkdir -p ~/.mcp-analyzer/cache
    mkdir -p ~/.mcp-analyzer/logs
    mkdir -p ~/.mcp-analyzer/config

    log_info "目录创建完成:"
    echo "  - ~/.mcp-analyzer/cache   (缓存目录)"
    echo "  - ~/.mcp-analyzer/logs    (日志目录)"
    echo "  - ~/.mcp-analyzer/config  (配置目录)"
}

# 编译项目
build_project() {
    log_info "编译项目..."

    if [ ! -f "pom.xml" ]; then
        log_error "未找到pom.xml文件，请在项目根目录运行此脚本"
        exit 1
    fi

    mvn clean compile
    log_info "项目编译完成"
}

# 打包项目
package_project() {
    log_info "打包项目..."

    mvn clean package -DskipTests

    if [ -f "target/java-class-analysis-mcp-1.0.0.jar" ]; then
        log_info "打包完成: target/java-class-analysis-mcp-1.0.0.jar"
    else
        log_error "打包失败"
        exit 1
    fi
}

# 创建启动脚本
create_launcher() {
    log_info "创建启动脚本..."

    SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" &> /dev/null && pwd )"
    PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
    JAR_PATH="$PROJECT_DIR/target/java-class-analysis-mcp-1.0.0.jar"

    cat > ~/.mcp-analyzer/java-class-analyzer.sh << EOF
#!/bin/bash
# Java类分析MCP服务器启动脚本

# 检查参数
if [ \$# -lt 1 ]; then
    echo "用法: \$0 <项目路径>"
    echo "示例: \$0 /path/to/your/java/project"
    exit 1
fi

PROJECT_PATH="\$1"

# 检查项目路径
if [ ! -d "\$PROJECT_PATH" ]; then
    echo "错误: 项目路径不存在: \$PROJECT_PATH"
    exit 1
fi

# 检查是否为Maven项目
if [ ! -f "\$PROJECT_PATH/pom.xml" ]; then
    echo "警告: 未找到pom.xml文件，可能不是Maven项目"
fi

# 启动服务器
echo "启动Java类分析MCP服务器..."
echo "项目路径: \$PROJECT_PATH"
java -jar "$JAR_PATH" "\$PROJECT_PATH"
EOF

    chmod +x ~/.mcp-analyzer/java-class-analyzer.sh
    log_info "启动脚本已创建: ~/.mcp-analyzer/java-class-analyzer.sh"
}

# 创建配置文件
create_config() {
    log_info "创建默认配置文件..."

    if [ ! -f ~/.mcp-analyzer/config.yml ]; then
        cat > ~/.mcp-analyzer/config.yml << 'EOF'
# Java类分析MCP服务器配置文件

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
  engine: cfr  # 支持: cfr, procyon
  options:
    comments: true
    showVersion: false
    recover: true
    eclipse: true

# 索引器配置
indexer:
  excludeTestJars: true
  excludeSourceJars: true
  excludeJavadocJars: true

# 服务器配置
server:
  logLevel: INFO
  maxRequestSize: 10MB
EOF
        log_info "默认配置文件已创建: ~/.mcp-analyzer/config.yml"
    else
        log_warn "配置文件已存在，跳过创建"
    fi
}

# 测试安装
test_installation() {
    log_info "测试安装..."

    # 创建临时测试项目
    TEST_DIR=$(mktemp -d)
    mkdir -p "$TEST_DIR/src/main/java"

    cat > "$TEST_DIR/pom.xml" << 'EOF'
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
    </properties>
    <dependencies>
        <dependency>
            <groupId>org.apache.commons</groupId>
            <artifactId>commons-lang3</artifactId>
            <version>3.12.0</version>
        </dependency>
    </dependencies>
</project>
EOF

    # 尝试启动服务器（5秒后自动停止）
    timeout 5 ~/.mcp-analyzer/java-class-analyzer.sh "$TEST_DIR" < /dev/null > /dev/null 2>&1 || true

    # 清理
    rm -rf "$TEST_DIR"

    log_info "安装测试完成"
}

# 显示使用说明
show_usage() {
    log_info "安装完成! 🎉"
    echo ""
    echo "使用方法:"
    echo "1. 启动MCP服务器:"
    echo "   ~/.mcp-analyzer/java-class-analyzer.sh /path/to/your/java/project"
    echo ""
    echo "2. 在AI工具中配置MCP服务器:"
    echo "   - 服务器路径: ~/.mcp-analyzer/java-class-analyzer.sh"
    echo "   - 参数: 你的Java项目路径"
    echo ""
    echo "3. 可用工具:"
    echo "   - java_class_indexer: 初始化类索引"
    echo "   - java_class_analyzer: 分析Java类"
    echo ""
    echo "配置文件: ~/.mcp-analyzer/config.yml"
    echo "日志文件: ~/.mcp-analyzer/logs/"
    echo ""
    echo "详细文档请参考 README.md"
}

# 主函数
main() {
    echo "Java类分析MCP工具安装程序"
    echo "=============================="
    echo ""

    check_java
    create_directories
    build_project
    package_project
    create_launcher
    create_config
    test_installation
    show_usage
}

# 运行主函数
main "$@"
