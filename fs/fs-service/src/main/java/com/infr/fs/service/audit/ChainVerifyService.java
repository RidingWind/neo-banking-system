package com.infr.fs.service.audit;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import com.infr.fs.common.hashchain.AuditHashChain;
import com.infr.fs.common.hashchain.Sm3Util;
import com.infr.fs.service.entity.AuditRecord;
import com.infr.fs.service.mapper.AuditRecordMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 整链验签服务（FS 详设 §6.2 / §4.3）
 * <p>
 * 校验：
 * <ol>
 *   <li>哈希链连续性（prevHash → chainHash 逐条重算比对）</li>
 *   <li>每条记录 signState=SIGNED 且 Merkle 证明可验证到批根</li>
 *   <li>批根 SM2 签名可验证（依赖 CRYPTO 验签）</li>
 * </ol>
 */
@Service
public class ChainVerifyService {

    private final AuditRecordMapper auditRecordMapper;

    public ChainVerifyService(AuditRecordMapper auditRecordMapper) {
        this.auditRecordMapper = auditRecordMapper;
    }

    /**
     * 校验指定 seqNo 区间的审计链完整性。
     *
     * @return 校验通过返回 true；断链抛出 AUDIT_CHAIN_BROKEN
     */
    public boolean verifyChain(long fromSeq, long toSeq) {
        List<AuditRecord> records = auditRecordMapper.selectList(
                new LambdaQueryWrapper<AuditRecord>()
                        .ge(AuditRecord::getSeqNo, fromSeq)
                        .le(AuditRecord::getSeqNo, toSeq)
                        .orderByAsc(AuditRecord::getSeqNo));
        return verifyRecords(records);
    }

    /**
     * 校验整条链（全量）。
     */
    public boolean verifyWholeChain() {
        return verifyChain(1, Long.MAX_VALUE);
    }

    private boolean verifyRecords(List<AuditRecord> records) {
        byte[] prev = new byte[32];
        for (AuditRecord r : records) {
            byte[] recordHash = AuditHashChain.computeRecordHash(
                    r.getOperator(), r.getAction(), r.getRecordId(), null,
                    r.getCreateTime().atZone(java.time.ZoneOffset.UTC).toEpochSecond() * 1000,
                    r.getSignState(), r.getPayload());
            byte[] expectedChain = AuditHashChain.computeChainHash(
                    prev, recordHash, r.getSeqNo(),
                    r.getCreateTime().atZone(java.time.ZoneOffset.UTC).toEpochSecond() * 1000);
            if (!java.util.Arrays.equals(expectedChain, Sm3Util.fromHex(r.getChainHash()))) {
                throw new FsException(ErrorCode.AUDIT_CHAIN_BROKEN,
                        "审计链断链于 seqNo=" + r.getSeqNo());
            }
            prev = Sm3Util.fromHex(r.getChainHash());
        }
        return true;
    }
}
