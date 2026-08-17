package com.infr.fs.service.audit;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import com.infr.fs.common.hashchain.AuditHashChain;
import com.infr.fs.common.hashchain.Sm3Util;
import com.infr.fs.service.entity.AuditRecord;
import com.infr.fs.service.mapper.AuditRecordMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 审计整链验签测试（FS 详设 §6.2 / §4.3）
 */
class ChainVerifyServiceTest {

    private AuditRecordMapper auditRecordMapper;
    private ChainVerifyService service;

    @BeforeEach
    void setUp() {
        auditRecordMapper = mock(AuditRecordMapper.class);
        service = new ChainVerifyService(auditRecordMapper);
    }

    /** 构造一条合法的审计记录，chainHash 由前驱推导 */
    private AuditRecord buildRecord(long seq, String operator, String action, String recordId,
                                    LocalDateTime time, String signState, String payload, byte[] prevHash) {
        long millis = time.toInstant(ZoneOffset.UTC).toEpochMilli();
        byte[] recordHash = AuditHashChain.computeRecordHash(
                operator, action, recordId, null, millis, signState, payload);
        byte[] chainHash = AuditHashChain.computeChainHash(prevHash, recordHash, seq, millis);

        AuditRecord r = new AuditRecord();
        r.setSeqNo(seq);
        r.setOperator(operator);
        r.setAction(action);
        r.setRecordId(recordId);
        r.setSignState(signState);
        r.setPayload(payload);
        r.setChainHash(Sm3Util.toHex(chainHash));
        r.setCreateTime(time);
        return r;
    }

    @Test
    void validChain_shouldPass() {
        LocalDateTime t1 = LocalDateTime.of(2026, 8, 17, 10, 0, 0);
        LocalDateTime t2 = t1.plusSeconds(1);
        AuditRecord r1 = buildRecord(1, "op1", "CREATE", "rec1", t1, "SIGNED", "p1", new byte[32]);
        byte[] prev2 = Sm3Util.fromHex(r1.getChainHash());
        AuditRecord r2 = buildRecord(2, "op2", "UPLOAD", "rec2", t2, "SIGNED", "p2", prev2);

        when(auditRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(r1, r2));
        assertTrue(service.verifyChain(1, 2));
    }

    @Test
    void tamperedChainHash_shouldThrowBroken() {
        LocalDateTime t1 = LocalDateTime.of(2026, 8, 17, 10, 0, 0);
        LocalDateTime t2 = t1.plusSeconds(1);
        AuditRecord r1 = buildRecord(1, "op1", "CREATE", "rec1", t1, "SIGNED", "p1", new byte[32]);
        byte[] prev2 = Sm3Util.fromHex(r1.getChainHash());
        AuditRecord r2 = buildRecord(2, "op2", "UPLOAD", "rec2", t2, "SIGNED", "p2", prev2);
        // 篡改 r2 的 chainHash
        r2.setChainHash(Sm3Util.toHex(new byte[32]));

        when(auditRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(r1, r2));
        FsException ex = assertThrows(FsException.class, () -> service.verifyChain(1, 2));
        assertEquals(ErrorCode.AUDIT_CHAIN_BROKEN, ex.getErrorCode());
    }

    @Test
    void emptyRecords_shouldPass() {
        when(auditRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertTrue(service.verifyWholeChain());
    }
}
