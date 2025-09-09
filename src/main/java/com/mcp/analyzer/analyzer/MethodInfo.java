package com.mcp.analyzer.analyzer;

import java.util.List;
import java.util.Map;

/**
 * 方法信息模型
 * 存储从类中解析出的方法信息
 */
public class MethodInfo {
    private String methodName;          // 方法名
    private String returnType;          // 返回类型
    private List<ParameterInfo> parameters; // 参数列表
    private List<String> exceptions;    // 异常列表
    private String modifiers;           // 修饰符 (public, private, static等)
    private String description;         // 方法描述（从javadoc解析）
    private Map<String, Object> annotations; // 注解信息
    private boolean isStatic;           // 是否为静态方法
    private boolean isAbstract;         // 是否为抽象方法
    private String signature;           // 完整方法签名

    public MethodInfo() {}

    public MethodInfo(String methodName, String returnType) {
        this.methodName = methodName;
        this.returnType = returnType;
    }

    /**
     * 参数信息内部类
     */
    public static class ParameterInfo {
        private String name;        // 参数名
        private String type;        // 参数类型
        private String description; // 参数描述
        private Map<String, Object> annotations; // 参数注解

        public ParameterInfo() {}

        public ParameterInfo(String name, String type) {
            this.name = name;
            this.type = type;
        }

        // Getters and Setters
        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public Map<String, Object> getAnnotations() {
            return annotations;
        }

        public void setAnnotations(Map<String, Object> annotations) {
            this.annotations = annotations;
        }

        @Override
        public String toString() {
            return type + " " + name;
        }
    }

    // Getters and Setters
    public String getMethodName() {
        return methodName;
    }

    public void setMethodName(String methodName) {
        this.methodName = methodName;
    }

    public String getReturnType() {
        return returnType;
    }

    public void setReturnType(String returnType) {
        this.returnType = returnType;
    }

    public List<ParameterInfo> getParameters() {
        return parameters;
    }

    public void setParameters(List<ParameterInfo> parameters) {
        this.parameters = parameters;
    }

    public List<String> getExceptions() {
        return exceptions;
    }

    public void setExceptions(List<String> exceptions) {
        this.exceptions = exceptions;
    }

    public String getModifiers() {
        return modifiers;
    }

    public void setModifiers(String modifiers) {
        this.modifiers = modifiers;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Map<String, Object> getAnnotations() {
        return annotations;
    }

    public void setAnnotations(Map<String, Object> annotations) {
        this.annotations = annotations;
    }

    public boolean isStatic() {
        return isStatic;
    }

    public void setStatic(boolean aStatic) {
        isStatic = aStatic;
    }

    public boolean isAbstract() {
        return isAbstract;
    }

    public void setAbstract(boolean anAbstract) {
        isAbstract = anAbstract;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        if (modifiers != null && !modifiers.isEmpty()) {
            sb.append(modifiers).append(" ");
        }
        sb.append(returnType).append(" ").append(methodName).append("(");

        if (parameters != null && !parameters.isEmpty()) {
            for (int i = 0; i < parameters.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(parameters.get(i).toString());
            }
        }

        sb.append(")");

        if (exceptions != null && !exceptions.isEmpty()) {
            sb.append(" throws ").append(String.join(", ", exceptions));
        }

        return sb.toString();
    }
}
