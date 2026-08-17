package com.infr.fs.sdk;

import com.infr.fs.common.idempotency.IdempotencyNormalizer;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * UploadRequest 与幂等键归一化集成测试（FS 详设 §3.1 / §4.2）。
 */
class UploadRequestTest {

    @Test
    void idemKeyGeneratedFromFields() {
        UploadRequest req = UploadRequest.builder()
                .bizSystem("  Trade-SYS ")
                .bizSerialNo("SN-001")
                .fileName("Report.pdf")
                .targetPath("/data/reports/")
                .build();
        String key = IdempotencyNormalizer.generateKey(
                req.getBizSystem(), req.getBizSerialNo(), req.getFileName(), req.getTargetPath());
        // bizSystem/fileName/targetPath 归一化（小写 + 去空白），bizSerialNo 原样保留
        assertThat(key).isEqualTo("trade-sys|SN-001|report.pdf|/data/reports/");
    }

    @Test
    void resolveBytesFromBytes() throws Exception {
        UploadRequest req = UploadRequest.builder()
                .fileBytes("hello".getBytes(StandardCharsets.UTF_8))
                .build();
        assertThat(new String(req.resolveBytes(), StandardCharsets.UTF_8)).isEqualTo("hello");
        assertThat(req.size()).isEqualTo(5L);
    }

    @Test
    void rejectWhenNoContent() {
        UploadRequest req = UploadRequest.builder().build();
        assertThatThrownBy(req::resolveBytes)
                .isInstanceOf(IllegalArgumentException.class);
    }
}
