package com.infr.fs.service.transfer;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;

import java.util.Set;

/**
 * 任务级状态机（FS 详设 §4.1）
 * <p>
 * 状态：Pending → Transferring → Verifying → Success
 *                              ↘ Failed
 *                  Pending → Cancelled（仅 Pending 可取消）
 *                  Transferring → Retrying → Transferring
 * <p>
 * 关键规则：
 * <ul>
 *   <li>取消：仅 Pending / Transferring 可取消，终态不可取消（TASK_NOT_CANCELLABLE）</li>
 *   <li>重试：Failed/超时 可转入 Retrying，Retrying 重新进入 Transferring</li>
 *   <li>幂等解包：终态（Success/Failed/Cancelled）返回既有状态，不重复执行</li>
 * </ul>
 */
public final class TaskStateMachine {

    public static final String PENDING = "Pending";
    public static final String TRANSFERRING = "Transferring";
    public static final String VERIFYING = "Verifying";
    public static final String SUCCESS = "Success";
    public static final String FAILED = "Failed";
    public static final String CANCELLED = "Cancelled";
    public static final String RETRYING = "Retrying";

    /** 终态 */
    public static final Set<String> FINAL_STATES =
            Set.of(SUCCESS, FAILED, CANCELLED);

    private TaskStateMachine() {
    }

    /**
     * 校验并返回目标状态。
     *
     * @param current 当前状态
     * @param target  目标状态
     * @throws FsException 非法迁移
     */
    public static String transition(String current, String target) {
        State from = State.of(current);
        State to = State.of(target);
        if (!from.canTo(to)) {
            throw new FsException(ErrorCode.INVALID_ARGUMENT,
                    "非法任务状态迁移: " + current + " -> " + target);
        }
        return target;
    }

    /**
     * 幂等解包：终态返回 target 本身（409 语义），非终态校验后返回。
     */
    public static String settle(String current, String target) {
        if (FINAL_STATES.contains(current)) {
            return current; // 终态不再迁移，直接返回既有状态
        }
        return transition(current, target);
    }

    public static boolean isFinal(String state) {
        return FINAL_STATES.contains(state);
    }

    /** 状态定义与迁移表 */
    public enum State {
        Pending(Set.of(TRANSFERRING, CANCELLED)),
        Transferring(Set.of(VERIFYING, FAILED, RETRYING, CANCELLED)),
        Verifying(Set.of(SUCCESS, FAILED)),
        Retrying(Set.of(TRANSFERRING, FAILED)),
        Success(Set.of()),
        Failed(Set.of(RETRYING)),
        Cancelled(Set.of());

        private final Set<String> allowed;

        State(Set<String> allowed) {
            this.allowed = allowed;
        }

        public boolean canTo(State other) {
            return allowed.contains(other.name());
        }

        public static State of(String name) {
            for (State s : values()) {
                if (s.name().equals(name)) {
                    return s;
                }
            }
            throw new FsException(ErrorCode.INTERNAL_ERROR, "未知任务状态: " + name);
        }
    }
}
