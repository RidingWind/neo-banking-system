package com.infr.fs.service.virus;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;

/**
 * 病毒扫描状态机（FS 详设 §4.4）
 * <p>
 * 状态：Pending → Scanning → Clean
 *                         ↘ Infected
 */
public final class ScanStateMachine {

    public static final String PENDING = "Pending";
    public static final String SCANNING = "Scanning";
    public static final String CLEAN = "Clean";
    public static final String INFECTED = "Infected";

    private ScanStateMachine() {
    }

    public static String transition(String current, String target) {
        boolean ok = switch (current) {
            case PENDING -> target.equals(SCANNING);
            case SCANNING -> target.equals(CLEAN) || target.equals(INFECTED);
            case CLEAN, INFECTED -> false; // 终态
            default -> false;
        };
        if (!ok) {
            throw new FsException(ErrorCode.INVALID_ARGUMENT,
                    "非法扫描状态迁移: " + current + " -> " + target);
        }
        return target;
    }
}
