package com.mcp.analyzer.analyzer;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 类信息模型
 * 存储从二方包中解析出的类信息
 */
public class ClassInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    private String className;           // 类全名
    private String packageName;         // 包名
    private String simpleClassName;     // 简单类名
    private String jarPath;            // 所在jar包路径
    private String sourceCode;         // 反编译后的源码
    private List<MethodInfo> methods;  // 方法列表
    private List<String> fields;       // 字段列表
    private List<String> imports;      // 导入包列表
    private String classType;          // 类类型：class/interface/enum/annotation
    private String superClass;         // 父类
    private List<String> interfaces;   // 实现的接口
    private Map<String, Object> annotations; // 注解信息
    private long lastModified;         // 最后修改时间

    public ClassInfo() {}

    public ClassInfo(String className, String jarPath) {
        this.className = className;
        this.jarPath = jarPath;

        // 解析包名和简单类名
        int lastDotIndex = className.lastIndexOf('.');
        if (lastDotIndex > 0) {
            this.packageName = className.substring(0, lastDotIndex);
            this.simpleClassName = className.substring(lastDotIndex + 1);
        } else {
            this.packageName = "";
            this.simpleClassName = className;
        }
    }

    // Getters and Setters
    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public String getSimpleClassName() {
        return simpleClassName;
    }

    public void setSimpleClassName(String simpleClassName) {
        this.simpleClassName = simpleClassName;
    }

    public String getJarPath() {
        return jarPath;
    }

    public void setJarPath(String jarPath) {
        this.jarPath = jarPath;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }

    public List<MethodInfo> getMethods() {
        return methods;
    }

    public void setMethods(List<MethodInfo> methods) {
        this.methods = methods;
    }

    public List<String> getFields() {
        return fields;
    }

    public void setFields(List<String> fields) {
        this.fields = fields;
    }

    public List<String> getImports() {
        return imports;
    }

    public void setImports(List<String> imports) {
        this.imports = imports;
    }

    public String getClassType() {
        return classType;
    }

    public void setClassType(String classType) {
        this.classType = classType;
    }

    public String getSuperClass() {
        return superClass;
    }

    public void setSuperClass(String superClass) {
        this.superClass = superClass;
    }

    public List<String> getInterfaces() {
        return interfaces;
    }

    public void setInterfaces(List<String> interfaces) {
        this.interfaces = interfaces;
    }

    public Map<String, Object> getAnnotations() {
        return annotations;
    }

    public void setAnnotations(Map<String, Object> annotations) {
        this.annotations = annotations;
    }

    public long getLastModified() {
        return lastModified;
    }

    public void setLastModified(long lastModified) {
        this.lastModified = lastModified;
    }

    @Override
    public String toString() {
        return "ClassInfo{" +
                "className='" + className + '\'' +
                ", jarPath='" + jarPath + '\'' +
                ", classType='" + classType + '\'' +
                ", methodCount=" + (methods != null ? methods.size() : 0) +
                '}';
    }
}
