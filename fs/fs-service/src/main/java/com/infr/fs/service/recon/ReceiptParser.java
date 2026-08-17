package com.infr.fs.service.recon;

import java.util.HashMap;
import java.util.Map;

/**
 * 回执解析器（FS 详设 §4.5）
 * <p>
 * 支持 SWIFT FIN / SWIFT FileAct / CIPS ISO 20022 三类回执的解析。
 * 此处为契约抽象 + 各渠道解析占位实现（生产接入渠道适配器）。
 */
public final class ReceiptParser {

    private ReceiptParser() {
    }

    /**
     * 解析回执原始内容，提取对账匹配字段。
     *
     * @param channel    回执渠道
     * @param receiptRaw 原始回执内容
     * @return 解析出的业务字段 map
     */
    public static Map<String, String> parse(String channel, String receiptRaw) {
        return switch (channel) {
            case "SWIFT-FIN" -> parseSwiftFin(receiptRaw);
            case "SWIFT-FileAct" -> parseSwiftFileAct(receiptRaw);
            case "CIPS-ISO20022" -> parseCips(receiptRaw);
            default -> parseGeneric(receiptRaw);
        };
    }

    private static Map<String, String> parseSwiftFin(String raw) {
        // 简化：提取关键标签（生产按 SWIFT MT 格式解析）
        Map<String, String> fields = new HashMap<>();
        fields.put("channel", "SWIFT-FIN");
        fields.put("msgId", extractTag(raw, "20"));
        fields.put("status", extractTag(raw, "79"));
        return fields;
    }

    private static Map<String, String> parseSwiftFileAct(String raw) {
        Map<String, String> fields = new HashMap<>();
        fields.put("channel", "SWIFT-FileAct");
        fields.put("msgId", extractTag(raw, "20"));
        fields.put("status", raw.contains("OK") ? "Matched" : "Mismatch");
        return fields;
    }

    private static Map<String, String> parseCips(String raw) {
        // ISO 20022 XML/JSON 回执
        Map<String, String> fields = new HashMap<>();
        fields.put("channel", "CIPS-ISO20022");
        fields.put("msgId", extractTag(raw, "MsgId"));
        fields.put("status", extractTag(raw, "Status"));
        return fields;
    }

    private static Map<String, String> parseGeneric(String raw) {
        Map<String, String> fields = new HashMap<>();
        fields.put("channel", "UNKNOWN");
        fields.put("status", raw.contains("MATCHED") ? "Matched" : "Mismatch");
        return fields;
    }

    private static String extractTag(String raw, String tag) {
        if (raw == null) {
            return "";
        }
        int idx = raw.indexOf(tag);
        if (idx < 0) {
            return "";
        }
        int start = idx + tag.length();
        // 跳过冒号/空格/XML标签闭合符等分隔符
        while (start < raw.length()
                && (raw.charAt(start) == ':' || raw.charAt(start) == ' ' || raw.charAt(start) == '\t'
                    || raw.charAt(start) == '>' || raw.charAt(start) == '=' || raw.charAt(start) == '[')) {
            start++;
        }
        int end = raw.length();
        for (int i = start; i < raw.length(); i++) {
            char c = raw.charAt(i);
            // 遇到这些字符即视为字段结束（行尾/下一标签/闭合符）
            if (c == '\n' || c == '\r' || c == '}' || c == '<') {
                end = i;
                break;
            }
        }
        return raw.substring(start, end).trim();
    }
}
