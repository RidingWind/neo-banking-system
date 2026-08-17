package com.infr.fs.service.audit;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import com.infr.fs.service.config.FsProperties;
import com.infr.fs.service.entity.AuditRecord;
import org.springframework.stereotype.Component;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * 异步签名队列（FS 详设 A-3 / §4.3）
 * <p>
 * 有界阻塞队列缓存待签名审计记录，由 {@link BatchSignService} 消费。
 * 队列积压超过阈值时抛出 SIGN_BACKLOG_WARN 告警（不阻塞写入）。
 */
@Component
public class AsyncSignQueue {

    private final BlockingQueue<AuditRecord> queue;

    public AsyncSignQueue(FsProperties props) {
        int capacity = props.getAudit().getQueueCapacity();
        this.queue = new ArrayBlockingQueue<>(capacity);
    }

    /**
     * 入队（有界，超阈值告警但业务可降级）。
     */
    public void offer(AuditRecord rec) {
        if (!queue.offer(rec)) {
            // 队列满：告警信号（SIGN_BACKLOG_WARN），记录仍已持久化，可后续补签
            throw new FsException(ErrorCode.SIGN_BACKLOG_WARN,
                    "签名队列积压，审计记录 signState=PENDING_SIGN 等待补签 seqNo=" + rec.getSeqNo());
        }
    }

    /**
     * 出队（阻塞）。
     */
    public AuditRecord take() throws InterruptedException {
        return queue.take();
    }

    /**
     * 非阻塞获取。
     */
    public AuditRecord poll(long timeoutMs) throws InterruptedException {
        return queue.poll(timeoutMs, TimeUnit.MILLISECONDS);
    }

    public int size() {
        return queue.size();
    }

    public int remainingCapacity() {
        return queue.remainingCapacity();
    }
}
