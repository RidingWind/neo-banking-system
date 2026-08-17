package com.infr.fs.sdk;

import com.infr.fs.api.dto.TransferOptions;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 上传请求（FS 详设 §3.1）
 * <p>
 * 携带幂等要素（bizSystem / bizSerialNo / fileName / targetPath）以生成幂等键；
 * 文件内容通过 {@link #fileBytes}（字节数组）或 {@link #filePath}（本地路径）二选一提供。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UploadRequest {

    /** 业务系统标识（参与幂等键归一化） */
    private String bizSystem;

    /** 业务流水号（原样保留，区分大小写，参与幂等键归一化） */
    private String bizSerialNo;

    /** 文件名 */
    private String fileName;

    /** 本地文件路径（与 {@link #fileBytes} 二选一） */
    private String filePath;

    /** 文件字节内容（与 {@link #filePath} 二选一） */
    private byte[] fileBytes;

    /** 目标路径（参与幂等键归一化） */
    private String targetPath;

    /** 通道 ID */
    private String channelId;

    /** 优先级（1-10，默认 5） */
    @Builder.Default
    private Integer priority = 5;

    /** 方向：UPLOAD / DOWNLOAD（默认 UPLOAD） */
    @Builder.Default
    private String direction = "UPLOAD";

    /** 传输选项（超时、重试、Webhook 等） */
    private TransferOptions options;

    /** 进度回调（同步轮询模式；与 options 中 Webhook 异步模式二选一） */
    private ProgressCallback progressCallback;

    /**
     * 取文件字节内容：优先本地路径读取，其次直接返回 {@link #fileBytes}。
     *
     * @return 文件字节
     * @throws java.io.IOException 本地路径读取失败
     */
    public byte[] resolveBytes() throws java.io.IOException {
        if (filePath != null && !filePath.isBlank()) {
            return java.nio.file.Files.readAllBytes(Paths.get(filePath));
        }
        if (fileBytes != null) {
            return fileBytes;
        }
        throw new IllegalArgumentException("filePath 与 fileBytes 至少提供一个");
    }

    /** 文件大小（用于进度与分片数计算） */
    public long size() {
        try {
            return resolveBytes().length;
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    /** 本地路径转 Path（可能不存在，仅做逻辑辅助） */
    public Path pathOrNull() {
        return filePath != null && !filePath.isBlank() ? Paths.get(filePath) : null;
    }
}
