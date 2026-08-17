package com.infr.fs.service.security;

import com.infr.fs.common.error.FsException;
import com.infr.fs.service.security.RbacService.Action;
import com.infr.fs.service.security.RbacService.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * FS 四权 RBAC 测试（FS 详设 §6.1）
 */
class RbacServiceTest {

    private RbacService service;

    @BeforeEach
    void setUp() {
        service = new RbacService();
    }

    @Test
    void writer_canCreateUploadCancelRetry() {
        service.grant("s1", Role.WRITER);
        assertDoesNotThrow(() -> service.check("s1", Action.CREATE));
        assertDoesNotThrow(() -> service.check("s1", Action.UPLOAD));
        assertDoesNotThrow(() -> service.check("s1", Action.CANCEL));
        assertDoesNotThrow(() -> service.check("s1", Action.RETRY));
        assertThrows(FsException.class, () -> service.check("s1", Action.QUERY));
        assertThrows(FsException.class, () -> service.check("s1", Action.EXPORT));
        assertThrows(FsException.class, () -> service.check("s1", Action.SEAL));
    }

    @Test
    void reader_canQueryTrace() {
        service.grant("s2", Role.READER);
        assertDoesNotThrow(() -> service.check("s2", Action.QUERY));
        assertDoesNotThrow(() -> service.check("s2", Action.TRACE));
        assertThrows(FsException.class, () -> service.check("s2", Action.CREATE));
        assertThrows(FsException.class, () -> service.check("s2", Action.EXPORT));
    }

    @Test
    void exporter_canExportDecrypt() {
        service.grant("s3", Role.EXPORTER);
        assertDoesNotThrow(() -> service.check("s3", Action.EXPORT));
        assertDoesNotThrow(() -> service.check("s3", Action.DECRYPT));
        assertThrows(FsException.class, () -> service.check("s3", Action.UPLOAD));
    }

    @Test
    void sealer_canSeal() {
        service.grant("s4", Role.SEALER);
        assertDoesNotThrow(() -> service.check("s4", Action.SEAL));
        assertThrows(FsException.class, () -> service.check("s4", Action.CREATE));
    }

    @Test
    void unauthorizedSubject_shouldReject() {
        assertThrows(FsException.class, () -> service.check("nobody", Action.QUERY));
    }

    @Test
    void grant_overwritesRole() {
        // 角色互斥：授予新角色覆盖旧角色
        service.grant("s5", Role.WRITER);
        assertDoesNotThrow(() -> service.check("s5", Action.CREATE));
        service.grant("s5", Role.READER);
        assertDoesNotThrow(() -> service.check("s5", Action.QUERY));
        assertThrows(FsException.class, () -> service.check("s5", Action.CREATE));
    }
}
