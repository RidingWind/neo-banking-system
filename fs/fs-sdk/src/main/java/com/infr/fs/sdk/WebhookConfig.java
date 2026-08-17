package com.infr.fs.sdk;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Webhook 配置（FS 详设 §3.1）
 * <p>
 * 异步回调模式下由服务端向指定 URL 推送进度 / 完成 / 失败事件；
 * 与 {@link ProgressCallback}（同步轮询模式）二者选其一。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebhookConfig {

    /** 进度 Webhook URL */
    private String progressUrl;

    /** 完成 Webhook URL */
    private String completeUrl;

    /** 失败 Webhook URL */
    private String failUrl;
}
