package com.infr.fs.service.gateway.controller;

import com.infr.fs.api.dto.ApiResp;
import com.infr.fs.api.dto.ReconNotifyRequest;
import com.infr.fs.api.dto.ReconResponse;
import com.infr.fs.service.recon.ReconciliationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 对账控制器（FS 详设 §二 接口 8-9）
 * <p>
 * POST /api/v1/recons           发送后创建对账记录
 * POST /api/v1/recons/notify    外部适配器回执通知（内部）
 */
@RestController
@RequestMapping("/api/v1/recons")
public class ReconController {

    private final ReconciliationService reconService;

    public ReconController(ReconciliationService reconService) {
        this.reconService = reconService;
    }

    /**
     * 发送后创建对账记录（接口 8）。
     */
    @PostMapping
    public ApiResp<ReconResponse> createRecon(@RequestBody CreateReconBody body) {
        return ApiResp.ok(reconService.createRecon(body.recordId, body.channel));
    }

    /**
     * 外部适配器回执通知（接口 9，内部通道）。
     */
    @PostMapping("/notify")
    public ApiResp<ReconResponse> notify(@Valid @RequestBody ReconNotifyRequest req) {
        return ApiResp.ok(reconService.notifyReceipt(req));
    }

    /** 创建对账的请求体 */
    public static class CreateReconBody {
        public String recordId;
        public String channel;
    }
}
