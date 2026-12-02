package com.laoliu.cas.common.exception.code;

import com.laoliu.cas.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 错误码唯一性守卫：同一 code 全包只允许一个权威定义.
 * <p>
 * 历史问题：BookErrorCode 与 ChatErrorCode 曾在 40020-40023 各自定义不同语义，
 * 前端按 code 映射文案时会串味。此测试在 CI 阶段拦截同类重复定义.
 *
 * @author forever-king
 */
class ErrorCodeUniquenessTest {

    private static final String CODE_PACKAGE = "com.laoliu.cas.common.exception.code";

    @Test
    void errorCodeValuesMustBeGloballyUnique() throws Exception {
        List<Class<?>> types = loadErrorCodeTypes();
        // 扫描失效时不能让测试假绿：包内至少 5 个错误码接口
        assertTrue(types.size() >= 5, "扫描到的错误码接口过少，疑似扫描失效: " + types.size());

        Map<Integer, List<String>> owners = new LinkedHashMap<>();
        for (Class<?> type : types) {
            for (Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) || field.getType() != ErrorCode.class) {
                    continue;
                }
                ErrorCode errorCode = (ErrorCode) field.get(null);
                owners.computeIfAbsent(errorCode.getCode(), code -> new ArrayList<>())
                        .add(type.getSimpleName() + "." + field.getName());
            }
        }

        List<String> conflicts = new ArrayList<>();
        owners.forEach((code, fields) -> {
            if (fields.size() > 1) {
                conflicts.add(code + " -> " + fields);
            }
        });
        assertTrue(conflicts.isEmpty(), "错误码重复定义，同一 code 只能有一个权威来源: " + conflicts);
    }

    /**
     * 扫描 classes 下的 code 包，新增错误码接口无需改测试.
     * <p>
     * 不能用 contextClassLoader.getResource()：测试类与被测类同包，会先命中 target/test-classes，
     * 那里只有测试类自身。这里从 ErrorCode 的 code source（target/classes）反推目录.
     * <p>
     * 不按类名后缀过滤，而是按「是否声明了 static ErrorCode 常量」识别，
     * 避免新增接口若未以 ErrorCode 结尾被静默漏检.
     */
    private List<Class<?>> loadErrorCodeTypes() throws Exception {
        URL url = ErrorCode.class.getProtectionDomain().getCodeSource().getLocation();
        assertNotNull(url, "无法定位 cas-common 的 classes 目录");
        File packageDir = new File(new File(url.toURI()), CODE_PACKAGE.replace('.', '/'));
        assertTrue(packageDir.isDirectory(), "未找到错误码包目录: " + packageDir);

        File[] classFiles = packageDir.listFiles((dir, name) ->
                name.endsWith(".class") && !name.contains("$") && !name.startsWith("package-info"));
        assertNotNull(classFiles, "读取错误码目录失败");
        assertTrue(classFiles.length > 0, "未扫描到任何类文件");

        List<Class<?>> types = new ArrayList<>();
        for (File file : classFiles) {
            String simpleName = file.getName()
                    .substring(0, file.getName().length() - ".class".length());
            Class<?> type = Class.forName(CODE_PACKAGE + "." + simpleName);
            boolean declaresErrorCodes = Arrays.stream(type.getDeclaredFields())
                    .anyMatch(field -> Modifier.isStatic(field.getModifiers())
                            && field.getType() == ErrorCode.class);
            if (declaresErrorCodes) {
                types.add(type);
            }
        }
        return types;
    }
}
