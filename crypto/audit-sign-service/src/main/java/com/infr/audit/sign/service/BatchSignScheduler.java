package com.infr.audit.sign.service;

import com.infr.crypto.common.audit.HashChain;
import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量签名调度（详设 §6.3）
 * <p>
 * DolphinScheduler 周期任务（每日），拉取 WORM 新增审计链块，批量调 KmsSm2Sign。
 * <p>
 * 流程：
 * <ol>
 *   <li>从 WORM 存储拉取昨日新增的未签名审计链块</li>
 *   <li>分批调用 {@link AuditSignServiceImpl#kmsSm2Sign} 进行 SM2 签名</li>
 *   <li>签名结果回写 WORM，标记链块为"已签名"</li>
 *   <li>记录批量签名摘要日志</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BatchSignScheduler {

    private final AuditSignServiceImpl auditSignService;

    @Value("${audit.sign.batch-size:500}")
    private int batchSize;

    @Value("${audit.sign.hsm-key-handle:audit-sm2-sign-key}")
    private String auditSignKeyHandle;

    /**
     * 每日批量签名调度（§6.3）
     * <p>
     * DolphinScheduler 周期任务，默认每日凌晨 02:00 执行。
     * cron 表达式由 application.yml 中 audit.sign.batch-cron 配置。
     */
    @Scheduled(cron = "${audit.sign.batch-cron:0 0 2 * * ?}")
    public void executeBatchSign() {
        log.info("=== 批量签名调度开始 ===");

        try {
            // 1. 从 WORM 存储拉取新增未签名审计链块
            List<HashChain.ChainNode> unsignedNodes = fetchUnsignedNodes();
            log.info("拉取到 {} 个未签名审计链块", unsignedNodes.size());

            if (unsignedNodes.isEmpty()) {
                log.info("无待签名审计链块，调度结束");
                return;
            }

            // 2. 分批签名
            int total = unsignedNodes.size();
            int success = 0;
            int failed = 0;
            List<String> failedRefs = new ArrayList<>();

            for (int i = 0; i < total; i += batchSize) {
                int end = Math.min(i + batchSize, total);
                List<HashChain.ChainNode> batch = unsignedNodes.subList(i, end);

                log.info("处理批次 {}/{}: size={}", (i / batchSize) + 1,
                        (total + batchSize - 1) / batchSize, batch.size());

                for (HashChain.ChainNode node : batch) {
                    try {
                        // 对每个链块的 chainHash 进行 SM2 签名
                        SignResult result = auditSignService.kmsSm2Sign(
                                node.chainHash(),
                                auditSignKeyHandle,
                                node.certSn()
                        );

                        // 签名结果回写 WORM
                        writeBackSignature(node.seqNo(), result);
                        success++;

                    } catch (CryptoException e) {
                        failed++;
                        failedRefs.add("seqNo=" + node.seqNo() + ": " + e.getErrorCode().code());
                        log.error("链块签名失败: seqNo={}", node.seqNo(), e);
                    }
                }
            }

            // 3. 记录批量签名摘要
            log.info("=== 批量签名调度完成: total={}, success={}, failed={} ===", total, success, failed);

            if (!failedRefs.isEmpty()) {
                log.warn("签名失败明细: {}", failedRefs);
                // 失败的链块进入补签队列，下一周期重试
                enqueueForRetry(failedRefs);
            }

        } catch (Exception e) {
            log.error("批量签名调度异常", e);
            throw new CryptoException(ErrorCode.AUDIT_SIGN_FAILED, "批量签名调度异常", e);
        }
    }

    /**
     * 从 WORM 存储拉取新增未签名审计链块
     */
    private List<HashChain.ChainNode> fetchUnsignedNodes() {
        // 实际实现：查询 WORM 存储中 status=UNSIGNED 的审计链块
        // 此处返回空列表作为占位
        return List.of();
    }

    /**
     * 签名结果回写 WORM 存储
     */
    private void writeBackSignature(long seqNo, SignResult result) {
        // 实际实现：更新 WORM 存储中链块的 signature + certSn + auditRef + status=SIGNED
        log.debug("回写签名: seqNo={}, auditRef={}", seqNo, result.getAuditRef());
    }

    /**
     * 失败的链块进入补签队列
     */
    private void enqueueForRetry(List<String> failedRefs) {
        // 实际实现：写入补签队列表，下一调度周期重试
        log.warn("{} 个链块进入补签队列", failedRefs.size());
    }
}
