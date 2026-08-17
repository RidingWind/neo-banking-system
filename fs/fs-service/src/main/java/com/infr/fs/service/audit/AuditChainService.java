package com.infr.fs.service.audit;

import com.infr.fs.common.hashchain.AuditHashChain;
import com.infr.fs.common.hashchain.Sm3Util;
import com.infr.fs.service.entity.AuditRecord;
import com.infr.fs.service.mapper.AuditRecordMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 审计链服务（FS 详设 §4.3）
 * <p>
 * 计算单条审计记录的 recordHash 与 chainHash，维护哈希链连续性。
 * <p>
 * chainHash = SM3(prevHash ‖ recordHash ‖ seqNo ‖ eventTime)
 */
@Service
public class AuditChainService {

    private final AuditRecordMapper auditRecordMapper;

    public AuditChainService(AuditRecordMapper auditRecordMapper) {
        this.auditRecordMapper = auditRecordMapper;
    }

    /**
     * 计算并填充审计记录的链式字段（prevHash + chainHash）。
     * 使用上一批最后一条记录的 chainHash 作为本批首条的 prevHash。
     */
    public void computeChain(AuditRecord record, byte[] prevChainHash) {
        long eventTime = System.currentTimeMillis();
        byte[] recordHash = AuditHashChain.computeRecordHash(
                record.getOperator(),
                record.getAction(),
                record.getRecordId(),
                null,
                eventTime,
                record.getSignState(),
                record.getPayload());

        byte[] prev = prevChainHash != null ? prevChainHash : new byte[32];
        long seqNo = record.getSeqNo();
        byte[] chainHash = AuditHashChain.computeChainHash(prev, recordHash, seqNo, eventTime);

        record.setPrevHash(prev.length == 0 ? null : Sm3Util.toHex(prev));
        record.setChainHash(Sm3Util.toHex(chainHash));
    }

    /**
     * 取当前哈希链的末端哈希（最后一条 AuditRecord 的 chainHash）。
     * 无记录时返回 null（新链起点）。
     */
    public byte[] getTailChainHash() {
        AuditRecord last = auditRecordMapper.selectOne(
                new LambdaQueryWrapper<AuditRecord>()
                        .orderByDesc(AuditRecord::getSeqNo)
                        .last("LIMIT 1"));
        if (last == null || last.getChainHash() == null) {
            return null;
        }
        return Sm3Util.fromHex(last.getChainHash());
    }

    /**
     * 按 seqNo 区间读取审计链节点。
     */
    public List<AuditHashChain.AuditChainNode> loadChain(long fromSeq, long toSeq) {
        List<AuditRecord> records = auditRecordMapper.selectList(
                new LambdaQueryWrapper<AuditRecord>()
                        .ge(AuditRecord::getSeqNo, fromSeq)
                        .le(AuditRecord::getSeqNo, toSeq)
                        .orderByAsc(AuditRecord::getSeqNo));
        List<AuditHashChain.AuditChainNode> nodes = new ArrayList<>();
        for (AuditRecord r : records) {
            byte[] recordHash = AuditHashChain.computeRecordHash(
                    r.getOperator(), r.getAction(), r.getRecordId(), null,
                    r.getCreateTime().atZone(java.time.ZoneOffset.UTC).toEpochSecond() * 1000,
                    r.getSignState(), r.getPayload());
            byte[] chainHash = Sm3Util.fromHex(r.getChainHash());
            byte[] prev = r.getPrevHash() != null ? Sm3Util.fromHex(r.getPrevHash()) : new byte[32];
            nodes.add(new AuditHashChain.AuditChainNode(
                    r.getSeqNo(), prev, recordHash, chainHash,
                    r.getCreateTime().atZone(java.time.ZoneOffset.UTC).toEpochSecond() * 1000,
                    null, null));
        }
        return nodes;
    }

    /**
     * 校验整条审计链（§6.2 整链验签）。
     *
     * @return true 表示链完整无篡改
     */
    public boolean verifyWholeChain() {
        List<AuditHashChain.AuditChainNode> nodes = loadChain(1, Long.MAX_VALUE);
        return AuditHashChain.verifyChain(nodes);
    }
}
