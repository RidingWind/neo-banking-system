package com.infr.fs.sdk;

import com.infr.fs.api.dto.ApiResp;
import com.infr.fs.api.dto.ChunkUploadRequest;
import com.infr.fs.api.dto.CreateTaskRequest;
import com.infr.fs.api.dto.DuplicateHit;
import com.infr.fs.api.dto.NextChunkResponse;
import com.infr.fs.api.dto.TaskResponse;
import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import com.infr.fs.common.idempotency.IdempotencyNormalizer;
import lombok.Builder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * FS 客户端 SDK：上传主流程客户端（FS 详设 §3.1）
 * <p>
 * 上传主流程：
 * <pre>
 * ① 归一化幂等键（§4.2）
 * ② POST /task 创建任务（携带 idemKey）
 * ③ 若 409 DUPLICATE：
 *    - 终态 → 透明返回首次结果（SUCCESS/FAILED 解包）
 *    - PROCESSING → pollUntilTerminal 轮询至终态
 * ④ 分片上传（断点续传，skip 已传分片）
 * ⑤ 进度回调（同步轮询 或 异步 Webhook）
 * </pre>
 * 网络 5xx / 超时触发指数退避重试（1s→2s→…→30s，封顶，最多 3 次）；409 DUPLICATE 不重试。
 * HTTP 调用使用 JDK 内建的 {@link java.net.http.HttpClient}，无需额外传输依赖。
 */
public class FsTransferClient {

    private static final Logger log = LoggerFactory.getLogger(FsTransferClient.class);

    /** 默认超时：30min */
    private static final long DEFAULT_TIMEOUT_MS = 30 * 60 * 1000L;
    /** 默认分片大小：4MB */
    private static final int DEFAULT_CHUNK_SIZE = 4 * 1024 * 1024;

    private final String baseUrl;
    private final HttpClient httpClient;
    private final RetryPolicy retryPolicy;
    private final long requestTimeoutMs;

    public FsTransferClient(String baseUrl) {
        this(baseUrl, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(),
                RetryPolicy.builder().build(), 30_000L);
    }

    /**
     * 全参数构造。
     *
     * @param baseUrl       服务端基础 URL，如 {@code http://fs-server:8080}
     * @param httpClient    自定义 HttpClient（可注入连接池、超时、TLS 等）
     * @param retryPolicy   重试策略
     * @param requestTimeoutMs 单次请求超时（毫秒），触发重试的"超时"条件之一
     */
    @Builder
    public FsTransferClient(String baseUrl, HttpClient httpClient,
                            RetryPolicy retryPolicy, long requestTimeoutMs) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("baseUrl must not be blank");
        }
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.httpClient = httpClient != null ? httpClient : HttpClient.newHttpClient();
        this.retryPolicy = retryPolicy != null ? retryPolicy : RetryPolicy.builder().build();
        this.requestTimeoutMs = requestTimeoutMs > 0 ? requestTimeoutMs : 30_000L;
    }

    /**
     * 执行上传主流程（FS 详设 §3.1）。
     *
     * @param request 上传请求
     * @return 传输结果
     * @throws FsException         业务错误（如参数非法、服务不可用重试耗尽）
     * @throws TimeoutException    终态轮询超时（options.timeout 默认 30min）
     * @throws InterruptedException 线程被中断
     */
    public TransferResult upload(UploadRequest request)
            throws FsException, TimeoutException, InterruptedException {
        long start = System.currentTimeMillis();
        long timeoutMs = resolveTimeout(request);
        byte[] content;
        try {
            content = request.resolveBytes();
        } catch (java.io.IOException e) {
            throw new FsException(ErrorCode.INTERNAL_ERROR, "failed to read file content: " + e.getMessage(), e);
        }
        if (content.length == 0) {
            throw new FsException(ErrorCode.INVALID_ARGUMENT, "empty file content");
        }

        String idemKey = IdempotencyNormalizer.generateKey(
                request.getBizSystem(), request.getBizSerialNo(),
                request.getFileName(), request.getTargetPath());
        log.debug("upload start idemKey={} size={}", idemKey, content.length);

        // ② 创建任务（带幂等键）
        CreateTaskRequest create = CreateTaskRequest.builder()
                .idempotencyKey(idemKey)
                .bizSystem(request.getBizSystem())
                .bizSerialNo(request.getBizSerialNo())
                .fileName(request.getFileName())
                .filePath(request.getFilePath() != null ? request.getFilePath() : request.getFileName())
                .targetPath(request.getTargetPath())
                .channelId(request.getChannelId())
                .priority(request.getPriority() != null ? request.getPriority() : 5)
                .direction(request.getDirection() != null ? request.getDirection() : "UPLOAD")
                .options(request.getOptions())
                .build();

        HttpCall<TaskResponse> createCall = () -> postJson("/task", SdkJson.toJson(create), TaskResponse.class);

        TaskResponse taskResp = executeWithRetry(createCall);
        String taskId = taskResp.getTaskId();

        // ③ 409 DUPLICATE 处理
        //    executeWithRetry 内对 409 DUPLICATE 已解包（见 executeWithRetry），
        //    终态直接返回，PROCESSING 在此轮询。
        if (taskResp.getStatus() != null && isTerminal(taskResp.getStatus())) {
            return buildResult(request, taskResp, content.length, start);
        }

        // ④ 分片上传（断点续传）
        uploadChunks(taskId, content, request, timeoutMs);

        // ⑤ 进度回调 + 等待终态
        boolean async = request.getOptions() != null
                && (request.getOptions().getCompleteUrl() != null || request.getOptions().getFailUrl() != null);
        if (async) {
            log.info("async mode, waiting terminal via polling fallback taskId={}", taskId);
        }

        // 等待终态：pollUntilTerminal interval=2s, maxWait=options.timeout
        String finalStatus = pollTaskToTerminal(taskId, timeoutMs);
        if (!isSuccess(finalStatus)) {
            return buildResult(request, taskResp, content.length, start)
                    .toBuilder()
                    .status(finalStatus)
                    .result(finalStatus)
                    .errorMessage("transfer reached terminal non-success status: " + finalStatus)
                    .build();
        }
        return buildResult(request, taskResp, content.length, start)
                .toBuilder()
                .status(finalStatus)
                .result(finalStatus)
                .build();
    }

    /**
     * 断点续传分片上传（FS 详设 §3.1 步骤④）。
     * 通过 /task/{id}/next-chunk 查询下一个待传分片，skip 已传分片。
     */
    private void uploadChunks(String taskId, byte[] content, UploadRequest request, long timeoutMs)
            throws TimeoutException, InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        ProgressCallback.Progress progress = ProgressCallback.Progress.of(
                taskId, 0, content.length, 0, chunkCount(content.length));
        notifyProgress(request, progress);

        while (true) {
            if (System.currentTimeMillis() > deadline) {
                throw new TimeoutException("chunk upload exceeded timeout: " + timeoutMs + "ms");
            }
            // 查询下一个待传分片
            NextChunkResponse next = executeWithRetry(
                    () -> getJson("/task/" + taskId + "/next-chunk", NextChunkResponse.class));
            int chunkNo = next.getNextChunkNo() == null ? -1 : next.getNextChunkNo();
            if (chunkNo < 0) {
                break; // 全部分片已传完
            }

            int totalChunks = next.getTotalChunks() != null ? next.getTotalChunks() : chunkCount(content.length);
            int completed = next.getCompletedChunks() != null ? next.getCompletedChunks() : 0;
            ChunkUploadRequest chunk = buildChunk(taskId, content, chunkNo, totalChunks);

            executeWithRetry(() -> postJson("/chunk", SdkJson.toJson(chunk), Void.class));

            long transferred = Math.min(content.length, (long) (completed + 1) * chunkSize(content.length));
            progress = ProgressCallback.Progress.of(taskId, transferred, content.length, completed + 1, totalChunks);
            notifyProgress(request, progress);
        }
    }

    private ChunkUploadRequest buildChunk(String taskId, byte[] content, int chunkNo, int totalChunks) {
        int chunkSize = chunkSize(content.length);
        int from = chunkNo * chunkSize;
        int to = Math.min(content.length, from + chunkSize);
        byte[] slice = java.util.Arrays.copyOfRange(content, from, to);
        return ChunkUploadRequest.builder()
                .taskId(taskId)
                .fileId(taskId) // fileId 由服务端按 task 解析
                .chunkNo(chunkNo)
                .chunkFingerprint(fingerprint(slice))
                .bytes(Base64.getEncoder().encodeToString(slice))
                .totalChunks(totalChunks)
                .build();
    }

    /**
     * 轮询任务直至终态（interval=2s, maxWait=timeout）。
     */
    private String pollTaskToTerminal(String taskId, long timeoutMs)
            throws TimeoutException, InterruptedException {
        return PollingUtil.pollUntilTerminal(taskId, timeoutMs, () -> {
            TaskResponse resp = executeWithRetry(() -> getJson("/task/" + taskId, TaskResponse.class));
            return resp != null ? resp.getStatus() : null;
        });
    }

    /**
     * 执行 HTTP 调用并应用指数退避重试（FS 详设 §3.1）。
     * <p>
     * 网络 5xx / 超时触发重试；409 DUPLICATE 不重试，直接按终态/PROCESSING 解包。
     */
    private <T> T executeWithRetry(HttpCall<T> call) {
        int attempts = 0;
        while (true) {
            try {
                return call.call();
            } catch (RetryableException re) {
                attempts++;
                if (attempts > retryPolicy.getMaxRetries()) {
                    throw re.getCause() instanceof FsException fe
                            ? fe
                            : new FsException(ErrorCode.INTERNAL_ERROR,
                                    "http retry exhausted after " + attempts + " attempts", re.getCause());
                }
                long backoff = retryPolicy.computeBackoffMs(attempts - 1);
                log.warn("retryable failure, attempt={}/{} backoff={}ms cause={}",
                        attempts, retryPolicy.getMaxRetries(), backoff, re.getMessage());
                sleep(backoff);
            }
        }
    }

    // ==================== HTTP 层 ====================

    private <T> T postJson(String path, String bodyJson, Class<T> respClass) {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofMillis(requestTimeoutMs))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8))
                .build();
        return send(req, respClass);
    }

    private <T> T getJson(String path, Class<T> respClass) {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofMillis(requestTimeoutMs))
                .header("Accept", "application/json")
                .GET()
                .build();
        return send(req, respClass);
    }

    /**
     * 发送请求并统一解析 ApiResp 封装。
     */
    @SuppressWarnings("unchecked")
    private <T> T send(HttpRequest req, Class<T> respClass) {
        HttpResponse<String> raw;
        try {
            raw = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (java.net.http.HttpTimeoutException e) {
            // HttpTimeoutException 是 IOException 的子类，需先捕获
            throw new RetryableException(new FsException(ErrorCode.SERVICE_UNAVAILABLE, "http timeout", e));
        } catch (IOException e) {
            throw new RetryableException(new FsException(ErrorCode.SERVICE_UNAVAILABLE, "io error: " + e.getMessage(), e));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FsException(ErrorCode.SERVICE_UNAVAILABLE, "interrupted during http call", e);
        }

        int status = raw.statusCode();
        String body = raw.body();

        // 网络 5xx → 可重试
        if (status >= 500 && status <= 599) {
            throw new RetryableException(new FsException(ErrorCode.SERVICE_UNAVAILABLE,
                    "server error status=" + status + " body=" + truncate(body)));
        }

        ApiResp<T> api;
        try {
            api = SdkJson.fromJson(body, ApiResp.class);
        } catch (Exception e) {
            throw new FsException(ErrorCode.INTERNAL_ERROR, "cannot parse response body=" + truncate(body), e);
        }
        if (api == null) {
            throw new FsException(ErrorCode.INTERNAL_ERROR, "empty response body");
        }

        // 409 DUPLICATE：幂等命中，不重试，按终态/PROCESSING 解包
        if (status == 409 || api.isDuplicate()) {
            DuplicateHit hit = SdkJson.fromJson(extractData(body), DuplicateHit.class);
            if (hit != null && hit.isTerminal()) {
                // 终态：透明返回首次结果
                if (respClass == Void.class) {
                    return null;
                }
                TaskResponse fake = new TaskResponse();
                fake.setTaskId(hit.getExistingTaskId());
                fake.setRecordId(hit.getExistingRecordId());
                fake.setStatus(hit.getStatus());
                return (T) fake;
            }
            // PROCESSING（或非终态）：交由上层轮询
            TaskResponse fake = new TaskResponse();
            fake.setTaskId(hit != null ? hit.getExistingTaskId() : null);
            fake.setRecordId(hit != null ? hit.getExistingRecordId() : null);
            fake.setStatus(hit != null ? hit.getStatus() : "PROCESSING");
            return (T) fake;
        }

        if (!api.isOk()) {
            throw new FsException(ErrorCode.INTERNAL_ERROR,
                    "api error code=" + api.getCode() + " message=" + api.getMessage());
        }
        if (respClass == Void.class) {
            return null;
        }
        if (respClass == ApiResp.class) {
            return (T) api;
        }
        // data 内为实际 DTO
        Object data = api.getData();
        if (data == null) {
            return null;
        }
        String dataJson = data instanceof String s ? s : SdkJson.toJson(data);
        T parsed = SdkJson.fromJson(dataJson, respClass);
        if (parsed == null) {
            parsed = fromApiData(data, respClass);
        }
        return parsed;
    }

    @SuppressWarnings("unchecked")
    private <T> T fromApiData(Object data, Class<T> respClass) {
        try {
            return SdkJson.fromJson(SdkJson.toJson(data), respClass);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从 ApiResp JSON 中提取 data 字段的原始 JSON 片段。
     */
    private static String extractData(String body) {
        java.util.regex.Pattern p = java.util.regex.Pattern.compile("\"data\"\\s*:\\s*\\{([^}]*)\\}");
        java.util.regex.Matcher m = p.matcher(body);
        if (m.find()) {
            return "{" + m.group(1) + "}";
        }
        return body;
    }

    // ==================== 工具 ====================

    private TransferResult buildResult(UploadRequest request, TaskResponse taskResp, long totalBytes, long start) {
        return TransferResult.builder()
                .taskId(taskResp.getTaskId())
                .recordId(taskResp.getRecordId())
                .status(taskResp.getStatus())
                .result(taskResp.getStatus())
                .transferredBytes(totalBytes)
                .totalBytes(totalBytes)
                .durationMs(System.currentTimeMillis() - start)
                .build();
    }

    private void notifyProgress(UploadRequest request, ProgressCallback.Progress progress) {
        if (request != null && request.getProgressCallback() != null) {
            request.getProgressCallback().onProgress(progress);
        }
    }

    private long resolveTimeout(UploadRequest request) {
        if (request.getOptions() != null && request.getOptions().getTimeout() != null) {
            return request.getOptions().getTimeout();
        }
        return DEFAULT_TIMEOUT_MS;
    }

    private static boolean isTerminal(String status) {
        return status != null && (status.toUpperCase().contains("SUCCESS")
                || status.toUpperCase().contains("FAILED")
                || status.toUpperCase().contains("CANCELLED"));
    }

    private static boolean isSuccess(String status) {
        return status != null && status.toUpperCase().contains("SUCCESS");
    }

    private static int chunkCount(long size) {
        return (int) ((size + chunkSize(size) - 1) / chunkSize(size));
    }

    private static int chunkSize(long size) {
        return size > 0 && size < DEFAULT_CHUNK_SIZE ? DEFAULT_CHUNK_SIZE : DEFAULT_CHUNK_SIZE;
    }

    private static String fingerprint(byte[] data) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(data);
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() > 200 ? s.substring(0, 200) + "..." : s;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FsException(ErrorCode.SERVICE_UNAVAILABLE, "interrupted during backoff sleep", e);
        }
    }

    // ==================== 内部类型 ====================

    @FunctionalInterface
    private interface HttpCall<T> {
        T call();
    }

    /** 可重试异常（网络 5xx / 超时）。 */
    private static final class RetryableException extends RuntimeException {
        RetryableException(Throwable cause) {
            super(cause);
        }
    }
}
