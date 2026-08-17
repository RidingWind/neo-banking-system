package com.infr.fs.service.recon;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 回执解析器测试（FS 详设 §4.5）
 * <p>
 * 覆盖 SWIFT FIN / SWIFT FileAct / CIPS ISO20022 / 通用格式。
 */
class ReceiptParserTest {

    @Test
    void swiftFin_shouldExtractTags() {
        String raw = "{1:F01BANKBEBBAXXX0000000000}\n"
                + "{2:O9401616090626BANKBEBBAXXX0000000000}\n"
                + "{3:{108:MSG001}}\n"
                + "{4:\n:20:MSGREFF001\n:79:ACCEPTED\n-}";
        Map<String, String> fields = ReceiptParser.parse("SWIFT-FIN", raw);
        assertEquals("SWIFT-FIN", fields.get("channel"));
        assertEquals("MSGREFF001", fields.get("msgId"));
        assertEquals("ACCEPTED", fields.get("status"));
    }

    @Test
    void swiftFileAct_shouldMatchOnOk() {
        String ok = "{20:REFF001}\nFileAct transfer OK";
        Map<String, String> okFields = ReceiptParser.parse("SWIFT-FileAct", ok);
        assertEquals("SWIFT-FileAct", okFields.get("channel"));
        assertEquals("REFF001", okFields.get("msgId"));
        assertEquals("Matched", okFields.get("status"));

        String bad = "{20:REFF002}\nFileAct transfer FAILED";
        Map<String, String> badFields = ReceiptParser.parse("SWIFT-FileAct", bad);
        assertEquals("Mismatch", badFields.get("status"));
    }

    @Test
    void cipsIso20022_shouldExtractMsgIdStatus() {
        String xml = "<?xml version=\"1.0\"?><PmtSts><MsgId>CIPS-20260817-01</MsgId><Status>ACCP</Status></PmtSts>";
        Map<String, String> fields = ReceiptParser.parse("CIPS-ISO20022", xml);
        assertEquals("CIPS-ISO20022", fields.get("channel"));
        assertEquals("CIPS-20260817-01", fields.get("msgId"));
        assertEquals("ACCP", fields.get("status"));
    }

    @Test
    void generic_shouldMatchOnMatched() {
        Map<String, String> ok = ReceiptParser.parse("UNKNOWN-CHANNEL", "PAYMENT MATCHED #123");
        assertEquals("UNKNOWN", ok.get("channel"));
        assertEquals("Matched", ok.get("status"));

        Map<String, String> bad = ReceiptParser.parse("UNKNOWN-CHANNEL", "payment pending");
        assertEquals("Mismatch", bad.get("status"));
    }

    @Test
    void nullRaw_shouldReturnEmptyTags() {
        Map<String, String> fields = ReceiptParser.parse("SWIFT-FIN", null);
        assertEquals("", fields.get("msgId"));
        assertEquals("", fields.get("status"));
        // 不应抛异常
        assertEquals("SWIFT-FIN", fields.get("channel"));
    }

    @Test
    void missingTag_shouldReturnEmpty() {
        Map<String, String> fields = ReceiptParser.parse("SWIFT-FIN", "{4:only status here}");
        // 字符串中不含 ":20:" 标签
        assertEquals("", fields.get("msgId"));
        assertNull(fields.get("nonexistent"));
    }
}
