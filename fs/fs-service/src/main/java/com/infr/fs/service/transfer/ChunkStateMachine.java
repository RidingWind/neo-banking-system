package com.infr.fs.service.transfer;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;

/**
 * 分片级状态机（FS 详设 §4.1）
 * <p>
 * 状态：Pending → Uploading → Done
 *                          ↘ Failed
 *                  Uploading → Failed（超时/指纹不符）
 *                  Failed → Uploading（重试）
 * <p>
 * 位点：分片 Done 后写入 StateCenter（chunk:done:{fileId}）作为断点续传位点。
 */
public final class ChunkStateMachine {

    public static final String PENDING = "Pending";
    public static final String UPLOADING = "Uploading";
    public static final String DONE = "Done";
    public static final String FAILED = "Failed";

    private ChunkStateMachine() {
    }

    public static String transition(String current, String target) {
        boolean ok = switch (current) {
            case PENDING -> target.equals(UPLOADING);
            case UPLOADING -> target.equals(DONE) || target.equals(FAILED);
            case FAILED -> target.equals(UPLOADING) || target.equals(DONE);
            case DONE -> false; // 终态，不再迁移
            default -> false;
        };
        if (!ok) {
            throw new FsException(ErrorCode.INVALID_ARGUMENT,
                    "非法分片状态迁移: " + current + " -> " + target);
        }
        return target;
    }
}
