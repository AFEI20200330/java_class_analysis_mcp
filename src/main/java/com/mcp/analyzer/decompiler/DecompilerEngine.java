package com.mcp.analyzer.decompiler;

/**
 * 反编译引擎接口
 * 定义反编译功能的统一接口，支持多种反编译器实现
 */
public interface DecompilerEngine {

    /**
     * 反编译指定的class文件
     *
     * @param jarPath jar包路径
     * @param className 要反编译的类全名
     * @return 反编译后的Java源码
     * @throws DecompilerException 反编译异常
     */
    String decompileClass(String jarPath, String className) throws DecompilerException;

    /**
     * 检查反编译器是否可用
     *
     * @return true如果可用，false否则
     */
    boolean isAvailable();

    /**
     * 获取反编译器名称
     *
     * @return 反编译器名称
     */
    String getName();

    /**
     * 反编译异常
     */
    class DecompilerException extends Exception {
        public DecompilerException(String message) {
            super(message);
        }

        public DecompilerException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
