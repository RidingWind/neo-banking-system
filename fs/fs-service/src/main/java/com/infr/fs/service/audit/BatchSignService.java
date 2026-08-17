package com.infr.fs.service.audit;

import com.infr.fs.common.crypto.CryptoClient;
import com.infr.fs.common.crypto.CryptoContracts;
import com.infr.fs.common.merkle.MerkleTree;
import com.infr.fs.common.hashchain.Sm3Util;
import com.infr.fs.service.config.FsProperties;
import com.infr.fs.service.entity.AuditRecord;
import com.infr.fs.service.mapper.AuditRecordMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 批量签名服务（FS 详设 §4.3, A-4）
 * <p>
 * 每批 BATCH=1000 条审计记录构建 Merkle 树，仅对根做 1 次 HSM SM2 签名。
 * 签名结果回填每条记录的 batchNo / merkleProof / signature / signState。
 * <p>
 * 触发策略：
 * <ul>
 *   <li>队列满 batchSize 立即签名</li>
 *   <li>每 5s 兜底触发（防止长时间低频流量饿死）</li>
 * </ul>
 */
@Service
public class BatchSignService {

    private static final Logger log = LoggerFactory.getLogger(BatchSignService.class);

    private final AsyncSignQueue queue;
    private final CryptoClient cryptoClient;
    private final AuditRecordMapper auditRecordMapper;
    private final FsProperties props;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "audit-batch-signer");
        t.setDaemon(true);
        return t;
    });

    public BatchSignService(AsyncSignQueue queue,
                            CryptoClient cryptoClient,
                            AuditRecordMapper auditRecordMapper,
                            FsProperties props) {
        this.queue = queue;
        this.cryptoClient = cryptoClient;
        this.auditRecordMapper = auditRecordMapper;
        this.props = props;
    }

    @PostConstruct
    public void start() {
        scheduler.scheduleWithFixedDelay(this::drainBatch, 0,
                props.getAudit().getResignIntervalMs(), TimeUnit.MILLISECONDS);
    }

    /**
     * 拉取一批记录（batchSize 或兜底当前可拉取的全部）。
     */
    public void drainBatch() {
        List<AuditRecord> batch = new ArrayList<>();
        int batchSize = props.getAudit().getBatchSize();
        try {
            AuditRecord first = queue.poll(props.getAudit().getResignIntervalMs());
            if (first != null) {
                batch.add(first);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        // 尽力凑满一批
        while (batch.size() < batchSize) {
            AuditRecord rec;
            try {
                rec = queue.poll(0);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            if (rec == null) {
                break;
            }
            batch.add(rec);
        }
        if (batch.isEmpty()) {
            return;
        }
        signBatch(batch);
    }

    /**
     * 对一批记录执行 Merkle 批签名。
     */
    public void signBatch(List<AuditRecord> batch) {
        try {
            // 1) 构建 Merkle 树（叶子 = chainHash）
            List<byte[]> leaves = new ArrayList<>();
            for (AuditRecord rec : batch) {
                leaves.add(Sm3Util.fromHex(rec.getChainHash()));
            }
            MerkleTree tree = MerkleTree.build(leaves);
            String batchNo = UUID.randomUUID().toString().replace("-", "");

            // 2) 仅对根做 1 次 HSM SM2 签名
            byte[] rootHash = tree.getRootHash();
            CryptoContracts.Sm2SignResponse resp = cryptoClient.auditSign(rootHash, null);
            if (resp == null) {
                // 降级：签名端点未就绪，保持 PENDING_SIGN，稍后补签
                log.warn("审计批签名降级 A-3：PENDING_SIGN 待补签，batchSize={}", batch.size());
                return;
            }

            // 3) 回填每条记录
            for (int i = 0; i < batch.size(); i++) {
                AuditRecord rec = batch.get(i);
                List<MerkleTree.MerkleProof> proof = tree.getProof(i);
                rec.setBatchNo(batchNo);
                rec.setMerkleProof(toJson(proof));
                rec.setSignature(resp.getSignature());
                rec.setSignKeyVersion(resp.getKeyVersion());
                rec.setSignState("SIGNED");
                auditRecordMapper.updateById(rec);
            }
            log.info("审计批签名完成 batchNo={}, count={}", batchNo, batch.size());
        } catch (Exception e) {
            log.error("审计批签名失败，batchSize={}", batch.size(), e);
        }
    }

    private String toJson(List<MerkleTree.MerkleProof> proof) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < proof.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            MerkleTree.MerkleProof p = proof.get(i);
            sb.append('{').append("\"sibling\":\"")
                    .append(Sm3Util.toHex(p.siblingHash()))
                    .append("\",\"isLeft\":").append(p.isLeft()).append('}');
        }
        return sb.append(']').toString();
    }
}
