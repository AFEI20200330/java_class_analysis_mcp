#!/bin/bash

# 项目初始化脚本
# 用于快速为现有Java项目配置MCP支持

set -e

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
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

log_debug() {
    echo -e "${BLUE}[DEBUG]${NC} $1"
}

# 显示帮助信息
show_help() {
    echo "Java类分析MCP工具项目初始化脚本"
    echo ""
    echo "用法: $0 [选项] <项目路径>"
    echo ""
    echo "选项:"
    echo "  -h, --help     显示此帮助信息"
    echo "  -v, --verbose  详细输出"
    echo "  -f, --force    强制覆盖现有配置"
    echo "  --dry-run      预览操作，不实际执行"
    echo ""
    echo "示例:"
    echo "  $0 /path/to/your/java/project"
    echo "  $0 --verbose --force ~/my-java-project"
    echo ""
}

# 解析命令行参数
VERBOSE=false
FORCE=false
DRY_RUN=false
PROJECT_PATH=""

while [[ $# -gt 0 ]]; do
    case $1 in
        -h|--help)
            show_help
            exit 0
            ;;
        -v|--verbose)
            VERBOSE=true
            shift
            ;;
        -f|--force)
            FORCE=true
            shift
            ;;
        --dry-run)
            DRY_RUN=true
            shift
            ;;
        -*)
            log_error "未知选项: $1"
            show_help
            exit 1
            ;;
        *)
            if [ -z "$PROJECT_PATH" ]; then
                PROJECT_PATH="$1"
            else
                log_error "只能指定一个项目路径"
                exit 1
            fi
            shift
            ;;
    esac
done

# 检查项目路径
if [ -z "$PROJECT_PATH" ]; then
    log_error "请指定项目路径"
    show_help
    exit 1
fi

# 规范化路径
PROJECT_PATH=$(realpath "$PROJECT_PATH" 2>/dev/null || echo "$PROJECT_PATH")

# 详细日志
verbose_log() {
    if [ "$VERBOSE" = true ]; then
        log_debug "$1"
    fi
}

# 干预执行
execute_command() {
    local cmd="$1"
    local desc="$2"

    if [ "$DRY_RUN" = true ]; then
        echo "[DRY-RUN] $desc: $cmd"
    else
        verbose_log "执行: $cmd"
        eval "$cmd"
    fi
}

# 检查项目
check_project() {
    log_info "检查项目: $PROJECT_PATH"

    if [ ! -d "$PROJECT_PATH" ]; then
        log_error "项目目录不存在: $PROJECT_PATH"
        exit 1
    fi

    cd "$PROJECT_PATH"

    # 检查是否为Java项目
    if [ -f "pom.xml" ]; then
        log_info "检测到Maven项目"
        PROJECT_TYPE="maven"
    elif [ -f "build.gradle" ] || [ -f "build.gradle.kts" ]; then
        log_info "检测到Gradle项目"
        PROJECT_TYPE="gradle"
        log_warn "Gradle项目支持有限，建议使用Maven项目"
    else
        log_warn "未检测到标准构建文件，尝试通用Java项目配置"
        PROJECT_TYPE="java"
    fi

    # 检查Java源码目录
    if [ -d "src/main/java" ]; then
        verbose_log "发现Java源码目录: src/main/java"
    elif [ -d "src" ]; then
        verbose_log "发现源码目录: src"
    else
        log_warn "未找到标准Java源码目录"
    fi
}

# 创建MCP配置
create_mcp_config() {
    log_info "创建MCP配置文件..."

    local config_file="$PROJECT_PATH/.mcp-analyzer/config.yml"

    if [ -f "$config_file" ] && [ "$FORCE" != true ]; then
        log_warn "配置文件已存在，使用 --force 选项覆盖"
        return
    fi

    execute_command "mkdir -p '$PROJECT_PATH/.mcp-analyzer'" "创建配置目录"

    cat > "$config_file" << 'EOF'
# Java类分析MCP服务器项目配置
# 该文件会覆盖全局配置

# 缓存配置
cache:
  enabled: true
  # 项目特定缓存目录
  directory: ./.mcp-analyzer/cache
  memory:
    maxSize: 5000
  disk:
    enabled: true

# 反编译器配置
decompiler:
  engine: cfr
  options:
    comments: true
    showVersion: false

# 索引器配置
indexer:
  excludeTestJars: true
  excludeSourceJars: true
  excludeJavadocJars: true
  # 项目特定排除模式
  excludePatterns:
    - ".*-test\\.jar"
    - ".*-sources\\.jar"
    - ".*-javadoc\\.jar"

# 项目特定配置
project:
  # 自定义类路径（如果需要）
  additionalClasspaths: []
  # 排除的包
  excludePackages:
    - "org.junit"
    - "org.mockito"
    - "org.springframework.test"

# 服务器配置
server:
  logLevel: INFO
EOF

    if [ "$DRY_RUN" != true ]; then
        log_info "配置文件已创建: $config_file"
    fi
}

# 创建忽略文件
create_ignore_files() {
    log_info "创建忽略文件..."

    # .gitignore
    local gitignore="$PROJECT_PATH/.gitignore"
    local mcp_ignore_block="
# MCP Java类分析工具
.mcp-analyzer/cache/
.mcp-analyzer/logs/
"

    if [ -f "$gitignore" ]; then
        if ! grep -q ".mcp-analyzer" "$gitignore"; then
            execute_command "echo '$mcp_ignore_block' >> '$gitignore'" "添加到.gitignore"
        else
            verbose_log ".gitignore已包含MCP忽略规则"
        fi
    else
        execute_command "echo '$mcp_ignore_block' > '$gitignore'" "创建.gitignore"
    fi

    # 创建本地忽略文件
    execute_command "mkdir -p '$PROJECT_PATH/.mcp-analyzer'" "创建配置目录"

    cat > "$PROJECT_PATH/.mcp-analyzer/.gitignore" << 'EOF'
# MCP分析工具缓存和临时文件
cache/
logs/
*.tmp
*.log
EOF

    if [ "$DRY_RUN" != true ]; then
        verbose_log "本地忽略文件已创建"
    fi
}

# 创建快速启动脚本
create_launcher_script() {
    log_info "创建项目启动脚本..."

    local launcher="$PROJECT_PATH/start-mcp-analyzer.sh"

    if [ -f "$launcher" ] && [ "$FORCE" != true ]; then
        log_warn "启动脚本已存在，使用 --force 选项覆盖"
        return
    fi

    cat > "$launcher" << EOF
#!/bin/bash
# 项目MCP服务器启动脚本
# 自动生成于: $(date)

PROJECT_DIR="\$(cd "\$(dirname "\${BASH_SOURCE[0]}")" && pwd)"

# 检查MCP工具是否已安装
if [ ! -f ~/.mcp-analyzer/java-class-analyzer.sh ]; then
    echo "❌ MCP工具未安装，请先运行安装脚本"
    echo "   curl -sSL https://raw.githubusercontent.com/your-repo/java-class-analysis-mcp/main/tools/setup.sh | bash"
    exit 1
fi

# 启动MCP服务器
echo "🚀 启动Java类分析MCP服务器..."
echo "📁 项目路径: \$PROJECT_DIR"

~/.mcp-analyzer/java-class-analyzer.sh "\$PROJECT_DIR"
EOF

    execute_command "chmod +x '$launcher'" "设置执行权限"

    if [ "$DRY_RUN" != true ]; then
        log_info "启动脚本已创建: $launcher"
    fi
}

# 创建使用说明
create_readme() {
    log_info "创建使用说明..."

    local readme="$PROJECT_PATH/.mcp-analyzer/README.md"

    cat > "$readme" << EOF
# Java类分析MCP工具配置

本项目已配置Java类分析MCP工具支持。

## 快速开始

1. **启动MCP服务器**:
   \`\`\`bash
   ./start-mcp-analyzer.sh
   \`\`\`

2. **在AI工具中配置**:
   - 服务器命令: \`$(pwd)/start-mcp-analyzer.sh\`
   - 或者直接使用: \`~/.mcp-analyzer/java-class-analyzer.sh $(pwd)\`

## 可用工具

- **java_class_indexer**: 初始化类索引
  \`\`\`json
  {
    "name": "java_class_indexer",
    "arguments": {
      "action": "init"
    }
  }
  \`\`\`

- **java_class_analyzer**: 分析Java类
  \`\`\`json
  {
    "name": "java_class_analyzer",
    "arguments": {
      "className": "com.example.MyClass"
    }
  }
  \`\`\`

## 配置文件

- **项目配置**: \`.mcp-analyzer/config.yml\`
- **全局配置**: \`~/.mcp-analyzer/config.yml\`
- **日志文件**: \`.mcp-analyzer/logs/\`

## 使用建议

1. 首次使用前运行 \`java_class_indexer\` 初始化索引
2. 大型项目建议调整缓存配置
3. 可以在 \`config.yml\` 中排除不需要的包

## 故障排除

- 检查Java版本 (需要11+): \`java -version\`
- 检查Maven: \`mvn -version\`
- 查看日志: \`tail -f .mcp-analyzer/logs/java-class-analyzer.log\`

更多信息请参考: https://github.com/your-repo/java-class-analysis-mcp
EOF

    if [ "$DRY_RUN" != true ]; then
        log_info "使用说明已创建: $readme"
    fi
}

# 验证配置
validate_setup() {
    log_info "验证配置..."

    # 检查必要文件
    local files=(
        ".mcp-analyzer/config.yml"
        "start-mcp-analyzer.sh"
        ".mcp-analyzer/README.md"
    )

    for file in "${files[@]}"; do
        if [ -f "$PROJECT_PATH/$file" ]; then
            verbose_log "✓ $file"
        else
            log_warn "✗ $file 不存在"
        fi
    done

    # 检查权限
    if [ -x "$PROJECT_PATH/start-mcp-analyzer.sh" ]; then
        verbose_log "✓ 启动脚本有执行权限"
    else
        log_warn "✗ 启动脚本没有执行权限"
    fi
}

# 显示完成信息
show_completion() {
    log_info "项目初始化完成! 🎉"
    echo ""
    echo "📁 项目: $PROJECT_PATH"
    echo "📋 项目类型: $PROJECT_TYPE"
    echo ""
    echo "🚀 下一步:"
    echo "1. 启动MCP服务器:"
    echo "   cd '$PROJECT_PATH' && ./start-mcp-analyzer.sh"
    echo ""
    echo "2. 在AI工具中配置MCP服务器，使用以下命令:"
    echo "   $PROJECT_PATH/start-mcp-analyzer.sh"
    echo ""
    echo "3. 首次使用时运行索引工具:"
    echo "   java_class_indexer {\"action\": \"init\"}"
    echo ""
    echo "📖 详细说明请查看: .mcp-analyzer/README.md"
}

# 主函数
main() {
    echo "Java类分析MCP工具项目初始化"
    echo "================================"
    echo ""

    if [ "$DRY_RUN" = true ]; then
        echo "🔍 预览模式 (不会实际修改文件)"
        echo ""
    fi

    check_project
    create_mcp_config
    create_ignore_files
    create_launcher_script
    create_readme

    if [ "$DRY_RUN" != true ]; then
        validate_setup
    fi

    show_completion
}

# 运行主函数
main "$@"
