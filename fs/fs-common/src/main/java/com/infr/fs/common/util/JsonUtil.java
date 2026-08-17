package com.infr.fs.common.util;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 简易 JSON 工具（避免引入 Jackson 依赖到 common 模块）
 * <p>
 * 仅用于 CryptoClient 的请求/响应序列化。
 * 生产环境建议替换为 Jackson 或 Gson。
 */
public final class JsonUtil {

    private JsonUtil() {
    }

    /**
     * 将对象序列化为 JSON（基于反射的简易实现）
     */
    public static String toJson(Object obj) {
        if (obj == null) return "null";
        if (obj instanceof String s) return quote(s);
        if (obj instanceof Number || obj instanceof Boolean) return obj.toString();

        try {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (java.lang.reflect.Field field : obj.getClass().getDeclaredFields()) {
                field.setAccessible(true);
                Object value = field.get(obj);
                if (value == null) continue;
                if (!first) sb.append(",");
                sb.append(quote(field.getName())).append(":");
                sb.append(toJsonValue(value));
                first = false;
            }
            sb.append("}");
            return sb.toString();
        } catch (Exception e) {
            throw new FsException(ErrorCode.INTERNAL_ERROR, "toJson failed", e);
        }
    }

    private static String toJsonValue(Object value) {
        if (value == null) return "null";
        if (value instanceof String s) return quote(s);
        if (value instanceof Number || value instanceof Boolean) return value.toString();
        return quote(String.valueOf(value));
    }

    /**
     * 从 JSON 反序列化（基于正则的简易实现，仅提取字段值）
     */
    @SuppressWarnings("unchecked")
    public static <T> T fromJson(String json, Class<T> clazz) throws Exception {
        if (clazz == String.class) return (T) json;
        T obj = clazz.getDeclaredConstructor().newInstance();
        for (java.lang.reflect.Field field : clazz.getDeclaredFields()) {
            field.setAccessible(true);
            String fieldName = field.getName();
            Pattern p = Pattern.compile("\"" + fieldName + "\"\\s*:\\s*\"?([^\",}]+)\"?");
            Matcher m = p.matcher(json);
            if (m.find()) {
                String value = m.group(1);
                setFieldValue(field, obj, value);
            }
        }
        return obj;
    }

    private static void setFieldValue(java.lang.reflect.Field field, Object obj, String value) throws IllegalAccessException {
        Class<?> type = field.getType();
        if (type == String.class) {
            field.set(obj, value);
        } else if (type == Integer.class || type == int.class) {
            field.set(obj, Integer.parseInt(value));
        } else if (type == Long.class || type == long.class) {
            field.set(obj, Long.parseLong(value));
        } else if (type == Boolean.class || type == boolean.class) {
            field.set(obj, Boolean.parseBoolean(value));
        } else {
            field.set(obj, value);
        }
    }

    private static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r") + "\"";
    }
}
