package com.infr.fs.service.audit;

import com.infr.fs.common.statecenter.StateCenterClient;
import com.infr.fs.service.entity.AuditRecord;
import com.infr.fs.service.mapper.AuditRecordMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 审计服务（FS 详设 §4.3）
 * <p>
 * 职责：
 * <ul>
 *   <li>分配审计 seqNo（StateCenter 单调）</li>
 *   <li>计算哈希链字段（prevHash + chainHash）</li>
 *   <li>写入 DB + 独立 WORM 存储（§5.2 防篡改）</li>
 *   <li>进入异步签名队列（BatchSignService 消费）</li>
 * </ul>
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditRecordMapper auditRecordMapper;
    private final AuditChainService auditChainService;
    private final StateCenterClient stateCenter;
    private final AsyncSignQueue asyncSignQueue;
    /** WORM 存储适配（生产接入 MinIO WORM，此处为无操作占位） */
    private final WormSink wormSink;

    public AuditService(AuditRecordMapper auditRecordMapper,
                        AuditChainService auditChainService,
                        StateCenterClient stateCenter,
                        AsyncSignQueue asyncSignQueue,
                        WormSink wormSink) {
        this.auditRecordMapper = auditRecordMapper;
        this.auditChainService = auditChainService;
        this.stateCenter = stateCenter;
        this.asyncSignQueue = asyncSignQueue;
        this.wormSink = wormSink;
    }

    /**
     * 写入一条审计记录（同步返回）。
     *
     * @param action   动作类型
     * @param operator 操作者
     * @param recordId 关联记录
     * @param taskId   关联任务
     * @param payload  审计内容 JSON
     */
    public AuditRecord record(String action, String operator, String recordId, String taskId, String payload) {
        long seqNo = stateCenter.getNextAuditSeq();
        byte[] tail = auditChainService.getTailChainHash();

        AuditRecord rec = new AuditRecord();
        rec.setSeqNo(seqNo);
        rec.setAction(action);
        rec.setOperator(operator);
        rec.setRecordId(recordId);
        rec.setTaskId(taskId);
        rec.setPayload(payload);
        rec.setSignState("PENDING_SIGN"); // 先置待签，异步批签名
        rec.setCreateTime(LocalDateTime.now());

        auditChainService.computeChain(rec, tail);
        rec.setAuditId(UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE);
        auditRecordMapper.insert(rec);

        // 独立 WORM 落盘（防篡改第二层）
        wormSink.append(rec);
        // 进入异步签名队列（第三层）
        asyncSignQueue.offer(rec);

        return rec;
    }

    /**
     * WORM 存储适配接口（FS 详设 §5.2 独立 WORM）。
     */
    public interface WormSink {
        void append(AuditRecord rec);

        /** 默认无操作实现（生产替换为 MinIO WORM 写） */
        WormSink NOOP = rec -> log.debug("WORM write skipped (NOOP sink) seqNo={}", rec.getSeqNo());
    }
}
