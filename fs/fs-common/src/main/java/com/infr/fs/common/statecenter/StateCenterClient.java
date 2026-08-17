package com.infr.fs.common.statecenter;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * StateCenter 客户端（FS 详设 §5.3）
 * <p>
 * 强一致 KV 存储，用于：
 * <ul>
 *   <li>idem:{idemKey} → recordId（幂等快速查重，辅助，权威仍为 UNIQUE 索引）</li>
 *   <li>chunk:done:{fileId} → set&lt;chunkNo&gt;（断点续传位点）</li>
 *   <li>seq:global → integer（防重放单调序号 GET_INCR）</li>
 *   <li>seq:audit → integer（审计 seqNo 分配）</li>
 * </ul>
 * <p>
 * 这是接口抽象，生产环境应使用 etcd / Redis / ZooKeeper 等强一致存储实现。
 * 此处提供内存实现用于开发测试。
 */
public interface StateCenterClient {

    /**
     * 幂等快速查重（辅助，权威仍为 UNIQUE 索引）
     */
    String getIdempotentRecord(String idemKey);

    /**
     * 登记幂等键 → recordId 映射
     */
    void putIdempotentRecord(String idemKey, String recordId);

    /**
     * 获取已成功上传的分片号集合（断点续传位点）
     */
    Set<Integer> getDoneChunks(String fileId);

    /**
     * 追加已成功上传的分片号（强一致位点）
     */
    void appendDoneChunk(String fileId, int chunkNo);

    /**
     * 全局单调递增序号（防重放，切换不回退，REQ-U11）
     */
    long getNextSeq();

    /**
     * 审计 seqNo 分配
     */
    long getNextAuditSeq();

    /**
     * 内存实现（开发/测试用）
     */
    class InMemoryStateCenter implements StateCenterClient {

        private final java.util.Map<String, String> idemMap = new ConcurrentHashMap<>();
        private final java.util.Map<String, Set<Integer>> chunkMap = new ConcurrentHashMap<>();
        private final java.util.concurrent.atomic.AtomicLong globalSeq = new java.util.concurrent.atomic.AtomicLong(0);
        private final java.util.concurrent.atomic.AtomicLong auditSeq = new java.util.concurrent.atomic.AtomicLong(0);

        @Override
        public String getIdempotentRecord(String idemKey) {
            return idemMap.get(idemKey);
        }

        @Override
        public void putIdempotentRecord(String idemKey, String recordId) {
            idemMap.put(idemKey, recordId);
        }

        @Override
        public Set<Integer> getDoneChunks(String fileId) {
            return chunkMap.getOrDefault(fileId, Set.of());
        }

        @Override
        public void appendDoneChunk(String fileId, int chunkNo) {
            chunkMap.computeIfAbsent(fileId, k -> ConcurrentHashMap.newKeySet()).add(chunkNo);
        }

        @Override
        public long getNextSeq() {
            return globalSeq.incrementAndGet();
        }

        @Override
        public long getNextAuditSeq() {
            return auditSeq.incrementAndGet();
        }
    }
}
