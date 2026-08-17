package com.infr.fs.sdk;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 简易 JSON 序列化/反序列化工具（fs-sdk 内部使用，避免为 SDK 引入 Jackson 依赖）。
 * <p>
 * 足够支撑 FS 上传主流程所用到的扁平 DTO（CreateTaskRequest / ChunkUploadRequest / ApiResp / TaskResponse 等）。
 * 嵌套对象仅按字段提取标量值，复杂模型建议在应用侧替换为 Jackson/Gson。
 */
final class SdkJson {

    private SdkJson() {
    }

    /**
     * 将扁平 DTO 序列化为 JSON（仅序列化非空标量字段）。
     */
    static String toJson(Object obj) {
        if (obj == null) {
            return "null";
        }
        if (obj instanceof String s) {
            return quote(s);
        }
        if (obj instanceof Number || obj instanceof Boolean) {
            return obj.toString();
        }
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        try {
            for (java.lang.reflect.Field field : obj.getClass().getDeclaredFields()) {
                field.setAccessible(true);
                Object value = field.get(obj);
                if (value == null) {
                    continue;
                }
                if (!first) {
                    sb.append(",");
                }
                sb.append(quote(field.getName())).append(":").append(toJson(value));
                first = false;
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("SdkJson.toJson failed", e);
        }
        sb.append("}");
        return sb.toString();
    }

    /**
     * 从 JSON 反序列化为扁平 DTO（按字段名提取标量值）。
     */
    static <T> T fromJson(String json, Class<T> clazz) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            T obj = clazz.getDeclaredConstructor().newInstance();
            for (java.lang.reflect.Field field : clazz.getDeclaredFields()) {
                field.setAccessible(true);
                // 提取 "fieldName": value，value 为字符串或标量
                Pattern p = Pattern.compile("\"" + field.getName() + "\"\\s*:\\s*(?:\"([^\"]*)\"|([-+]?\\d+(?:\\.\\d+)?|[a-zA-Z]+))");
                Matcher m = p.matcher(json);
                if (m.find()) {
                    String strVal = m.group(1);
                    String rawVal = strVal != null ? strVal : m.group(2);
                    setField(field, obj, rawVal);
                }
            }
            return obj;
        } catch (Exception e) {
            throw new IllegalStateException("SdkJson.fromJson failed", e);
        }
    }

    private static void setField(java.lang.reflect.Field field, Object obj, String value)
            throws IllegalAccessException {
        if (value == null) {
            return;
        }
        Class<?> type = field.getType();
        if (type == String.class) {
            field.set(obj, value);
        } else if (type == Integer.class || type == int.class) {
            field.set(obj, Integer.parseInt(value));
        } else if (type == Long.class || type == long.class) {
            field.set(obj, Long.parseLong(value));
        } else if (type == Double.class || type == double.class) {
            field.set(obj, Double.parseDouble(value));
        } else if (type == Boolean.class || type == boolean.class) {
            field.set(obj, Boolean.parseBoolean(value));
        }
        // 复杂类型字段忽略（SDK 主流程不需要深层解析）
    }

    private static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r") + "\"";
    }
}
