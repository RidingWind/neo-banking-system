package com.infr.fs.service.gateway.controller;

import com.infr.fs.api.dto.ApiResp;
import com.infr.fs.api.dto.AuditVerifyRequest;
import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import com.infr.fs.service.audit.ChainVerifyService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 审计链校验控制器（FS 详设 §二 接口 7）
 * <p>
 * POST /api/v1/audits/verify  整链/区间验签
 */
@RestController
@RequestMapping("/api/v1/audits")
public class AuditController {

    private final ChainVerifyService chainVerifyService;

    public AuditController(ChainVerifyService chainVerifyService) {
        this.chainVerifyService = chainVerifyService;
    }

    /**
     * 审计链校验（接口 7）。
     */
    @PostMapping("/verify")
    public ApiResp<Map<String, Object>> verify(@Valid @RequestBody AuditVerifyRequest req) {
        boolean ok = chainVerifyService.verifyChain(req.getSeqFrom(), req.getSeqTo());
        if (!ok) {
            throw new FsException(ErrorCode.AUDIT_CHAIN_BROKEN, "审计链校验失败");
        }
        return ApiResp.ok(Map.of("passed", true, "from", req.getSeqFrom(), "to", req.getSeqTo()));
    }
}
