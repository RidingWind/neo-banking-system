package com.infr.fs.sdk;

/**
 * 进度回调接口（FS 详设 §3.1）
 * <p>
 * 上传主流程在每个分片上传成功后回调，用于同步轮询模式下的进度上报。
 * 异步 Webhook 模式下客户端不调用本回调，改由服务端向 {@link WebhookConfig#getProgressUrl()} 推送。
 */
@FunctionalInterface
public interface ProgressCallback {

    /**
     * 进度回调。
     *
     * @param progress 进度对象，含已传字节、总字节、百分比等
     */
    void onProgress(Progress progress);

    /**
     * 进度快照（fs-sdk 内置的轻量进度模型）。
     */
    record Progress(
            String taskId,
            long transferredBytes,
            long totalBytes,
            int completedChunks,
            int totalChunks,
            double percent) {

        public Progress {
            if (percent < 0) {
                percent = 0;
            } else if (percent > 100) {
                percent = 100;
            }
        }

        public static Progress of(String taskId, long transferredBytes, long totalBytes,
                                  int completedChunks, int totalChunks) {
            double pct = totalBytes <= 0 ? 0.0 : (double) transferredBytes / totalBytes * 100.0;
            return new Progress(taskId, transferredBytes, totalBytes, completedChunks, totalChunks, pct);
        }
    }
}
