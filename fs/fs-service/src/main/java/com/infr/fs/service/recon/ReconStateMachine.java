package com.infr.fs.service.recon;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;

/**
 * 对账状态机（FS 详设 §4.5）
 * <p>
 * 状态：Sent → Matched
 *             ↘ Mismatch → Resent → Sent
 *             ↘ Timeout  → Resent → Sent
 */
public final class ReconStateMachine {

    public static final String SENT = "Sent";
    public static final String MATCHED = "Matched";
    public static final String MISMATCH = "Mismatch";
    public static final String TIMEOUT = "Timeout";
    public static final String RESENT = "Resent";

    private ReconStateMachine() {
    }

    public static String transition(String current, String target) {
        boolean ok = switch (current) {
            case SENT -> target.equals(MATCHED) || target.equals(MISMATCH) || target.equals(TIMEOUT);
            case MISMATCH, TIMEOUT -> target.equals(RESENT);
            case RESENT -> target.equals(SENT);
            case MATCHED -> false; // 终态
            default -> false;
        };
        if (!ok) {
            throw new FsException(ErrorCode.INVALID_ARGUMENT,
                    "非法对账状态迁移: " + current + " -> " + target);
        }
        return target;
    }

    public static boolean isFinal(String state) {
        return MATCHED.equals(state);
    }
}
