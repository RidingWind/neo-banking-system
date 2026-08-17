package com.infr.key.service.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 幂等与事务服务（详设 §3.5）
 * <p>
 * 每个密码/密钥操作在进入 HSM 前写入平台侧事务日志（redo log），
 * 记录 Idempotency-Key、请求参数、KeyId/Version、时间、TraceId。
 * <p>
 * 切换时按"已提交 / 进行中（重放或回滚）/ 未开始（重试）"三态处理，
 * 保证结果确定、无重复副作用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IdempotencyService {

    /** 幂等键 → 事务状态 */
    private final Map<String, TxLog> txLogs = new ConcurrentHashMap<>();

    /**
     * 事务状态
     */
    public enum TxState {
        PENDING,      // 进行中
        COMMITTED,    // 已提交
        ROLLED_BACK   // 已回滚
    }

    /**
     * 事务日志记录
     */
    public record TxLog(
            String idempotencyKey,
            String operation,
            String keyId,
            Integer keyVersion,
            String traceId,
            long timestamp,
            TxState state,
            Object result    // 已提交的结果（用于重放返回）
    ) {
    }

    /**
     * 写入事务日志（进入 HSM 前）
     */
    public void beginTx(String idempotencyKey, String operation, String keyId,
                        Integer keyVersion, String traceId) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return; // 无幂等键不记录
        }
        TxLog existing = txLogs.get(idempotencyKey);
        if (existing != null) {
            log.info("幂等键已存在: key={}, state={}", idempotencyKey, existing.state());
            return;
        }
        TxLog log = new TxLog(idempotencyKey, operation, keyId, keyVersion,
                traceId, System.currentTimeMillis(), TxState.PENDING, null);
        txLogs.put(idempotencyKey, log);
    }

    /**
     * 提交事务（HSM 操作成功后）
     */
    public void commitTx(String idempotencyKey, Object result) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return;
        }
        TxLog existing = txLogs.get(idempotencyKey);
        if (existing == null) {
            log.warn("提交事务时找不到日志: key={}", idempotencyKey);
            return;
        }
        TxLog committed = new TxLog(
                existing.idempotencyKey(), existing.operation(), existing.keyId(),
                existing.keyVersion(), existing.traceId(), existing.timestamp(),
                TxState.COMMITTED, result);
        txLogs.put(idempotencyKey, committed);
    }

    /**
     * 回滚事务（HSM 操作失败时）
     */
    public void rollbackTx(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return;
        }
        TxLog existing = txLogs.get(idempotencyKey);
        if (existing == null) {
            return;
        }
        TxLog rolledBack = new TxLog(
                existing.idempotencyKey(), existing.operation(), existing.keyId(),
                existing.keyVersion(), existing.traceId(), existing.timestamp(),
                TxState.ROLLED_BACK, null);
        txLogs.put(idempotencyKey, rolledBack);
    }

    /**
     * 查询事务状态（切换时三态处理）
     *
     * @return 事务日志（null 表示未开始，可重试）
     */
    public TxLog getTxLog(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return null;
        }
        return txLogs.get(idempotencyKey);
    }
}
