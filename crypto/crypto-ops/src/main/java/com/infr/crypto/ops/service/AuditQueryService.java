package com.infr.crypto.ops.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.ops.dto.AuditLogDto;
import com.infr.crypto.ops.dto.ChainVerifyResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * 审计查询服务（详设 §9.1 审计接口）。
 * <p>
 * 当前为内存占位实现，后续替换为查询 audit-sign-service。
 */
@Slf4j
@Service
public class AuditQueryService {

    private final ConcurrentHashMap<Long, AuditLogDto.AuditEntry> logStore = new ConcurrentHashMap<>();
    private final AtomicLong seqGenerator = new AtomicLong(0);

    /**
     * 查询审计日志。
     *
     * @param action  操作类型过滤（可空）
     * @param operator 操作人过滤（可空）
     * @param limit   返回条数上限
     * @return 审计日志列表
     */
    public AuditLogDto queryLogs(String action, String operator, int limit) {
        List<AuditLogDto.AuditEntry> filtered = logStore.values().stream()
                .filter(e -> action == null || action.isBlank() || action.equals(e.getAction()))
                .filter(e -> operator == null || operator.isBlank() || operator.equals(e.getOperator()))
                .sorted((a, b) -> Long.compare(b.getSeq(), a.getSeq()))
                .limit(limit > 0 ? limit : 100)
                .collect(Collectors.toList());
        return AuditLogDto.builder()
                .logs(filtered)
                .total(logStore.size())
                .build();
    }

    /**
     * 校验审计哈希链完整性（详设 §7 审计链）。
     *
     * @return 校验结果
     */
    public ChainVerifyResult verifyChain() {
        List<AuditLogDto.AuditEntry> sorted = logStore.values().stream()
                .sorted((a, b) -> Long.compare(a.getSeq(), b.getSeq()))
                .collect(Collectors.toList());

        if (sorted.isEmpty()) {
            return ChainVerifyResult.builder()
                    .valid(true)
                    .checkedCount(0)
                    .breakAtSeq(-1)
                    .message("无审计记录，校验通过")
                    .build();
        }

        String prevHash = "GENESIS";
        for (AuditLogDto.AuditEntry entry : sorted) {
            if (!prevHash.equals(entry.getPrevHash())) {
                return ChainVerifyResult.builder()
                        .valid(false)
                        .checkedCount(sorted.size())
                        .breakAtSeq(entry.getSeq())
                        .message("哈希链断裂于 seq=" + entry.getSeq())
                        .build();
            }
            prevHash = entry.getCurrHash();
        }

        return ChainVerifyResult.builder()
                .valid(true)
                .checkedCount(sorted.size())
                .breakAtSeq(-1)
                .message("哈希链完整")
                .build();
    }

    /**
     * 导出审计日志（需审批，详设 §9.1 GET /api/v1/audit/export）。
     *
     * @param approved 是否已审批通过
     * @return 审计日志全量
     */
    public List<AuditLogDto.AuditEntry> exportLogs(boolean approved) {
        if (!approved) {
            throw new CryptoException(ErrorCode.APPROVAL_REQUIRED, "审计导出需双人审批");
        }
        return new ArrayList<>(logStore.values());
    }

    /**
     * 记录一条审计日志（内部方法，供其他服务调用）。
     *
     * @param operator 操作人
     * @param action   操作类型
     * @param resource 目标资源
     */
    public void record(String operator, String action, String resource) {
        long seq = seqGenerator.incrementAndGet();
        String prevHash = seq == 1 ? "GENESIS" : logStore.get(seq - 1).getCurrHash();
        String currHash = hash(prevHash + seq + operator + action + resource);
        AuditLogDto.AuditEntry entry = AuditLogDto.AuditEntry.builder()
                .seq(seq)
                .timestamp(Instant.now())
                .operator(operator)
                .action(action)
                .resource(resource)
                .prevHash(prevHash)
                .currHash(currHash)
                .build();
        logStore.put(seq, entry);
    }

    private String hash(String input) {
        // 占位：实际使用 com.infr.crypto.common.audit.Sm3Util
        return Integer.toHexString(input.hashCode());
    }
}
