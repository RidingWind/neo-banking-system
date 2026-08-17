package com.infr.fs.service.audit;

import com.infr.fs.service.entity.AuditRecord;
import com.infr.fs.service.mapper.AuditRecordMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 跨存储联合查询服务（FS 详设 §5.2 A-5）
 * <p>
 * 应用层组装，禁止跨库 JOIN：
 * <ul>
 *   <li>审计主数据：fs_audit_record（本库）</li>
 *   <li>审计签名批次：fs_audit_sign_batch（独立 WORM 库/存储）</li>
 *   <li>传输上下文：fs_transfer_record（本库）</li>
 * </ul>
 * 查询结果由应用层按 recordId/seqNo 关联合并。
 */
@Service
public class CrossStorageQueryService {

    private final AuditRecordMapper auditRecordMapper;

    public CrossStorageQueryService(AuditRecordMapper auditRecordMapper) {
        this.auditRecordMapper = auditRecordMapper;
    }

    /**
     * 按条件分页查询审计记录（关联签名批次信息在应用层组装）。
     */
    public Page<AuditRecord> queryAudit(String action, String operator, String recordId,
                                        long pageNum, long pageSize) {
        LambdaQueryWrapper<AuditRecord> qw = new LambdaQueryWrapper<>();
        if (action != null && !action.isEmpty()) {
            qw.eq(AuditRecord::getAction, action);
        }
        if (operator != null && !operator.isEmpty()) {
            qw.like(AuditRecord::getOperator, operator);
        }
        if (recordId != null && !recordId.isEmpty()) {
            qw.eq(AuditRecord::getRecordId, recordId);
        }
        qw.orderByDesc(AuditRecord::getSeqNo);
        return auditRecordMapper.selectPage(new Page<>(pageNum, pageSize), qw);
    }

    /**
     * 按 recordId 查询该传输记录的全部审计轨迹（跨存储组装示意）。
     */
    public List<AuditRecord> traceByRecord(String recordId) {
        return auditRecordMapper.selectList(
                new LambdaQueryWrapper<AuditRecord>()
                        .eq(AuditRecord::getRecordId, recordId)
                        .orderByAsc(AuditRecord::getSeqNo));
    }
}
