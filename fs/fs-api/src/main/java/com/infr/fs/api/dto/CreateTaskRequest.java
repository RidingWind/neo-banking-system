package com.infr.fs.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 创建传输任务请求（FS 详设 §二 接口 1）
 * <p>
 * 客户端必须携带 idempotencyKey（由 SDK 按归一化规则生成，见 §4.2）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTaskRequest {

    /** 幂等键（SDK 归一化生成，服务侧 UNIQUE 索引为最终权威） */
    @NotBlank
    private String idempotencyKey;

    /** 业务系统标识 */
    @NotBlank
    private String bizSystem;

    /** 业务流水号（原样保留，保语义，区分大小写） */
    @NotBlank
    private String bizSerialNo;

    /** 文件名 */
    @NotBlank
    private String fileName;

    /** 文件路径 */
    @NotBlank
    private String filePath;

    /** 目标路径（参与幂等键归一化） */
    @NotBlank
    private String targetPath;

    /** 通道 ID */
    @NotBlank
    private String channelId;

    /** 优先级（1-10，默认 5） */
    @Builder.Default
    private Integer priority = 5;

    /** 方向：UPLOAD / DOWNLOAD */
    @NotBlank
    private String direction;

    /** 传输选项（超时、重试策略、回调） */
    private TransferOptions options;
}
