package com.infr.crypto.ops.controller;

import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.ops.common.ApiResult;
import com.infr.crypto.ops.dto.SealFlowDto;
import com.infr.crypto.ops.dto.SealRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 封存流程控制器（详设 §9.1 封存接口）。
 * <p>
 * 密钥销毁/迁移等高危操作须通过封存审批流程（§6 封存机制），
 * 申请人发起 → 审批人审批 → 执行。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/seal")
@RequiredArgsConstructor
public class SealController {

    // 内存占位存储
    private final Map<String, SealFlowDto> flowStore = new ConcurrentHashMap<>();
    private final AtomicInteger idSeq = new AtomicInteger(0);

    /**
     * 发起封存流程（详设 §9.1 POST /api/v1/seal）。
     * <p>
     * 申请人提交封存请求，系统创建流程并等待审批。
     *
     * @param request 封存请求
     * @return 统一响应，data 为 {@link SealFlowDto}
     */
    @PostMapping
    public ApiResult<SealFlowDto> initiateSeal(@RequestBody SealRequest request) {
        String flowId = "seal-" + idSeq.incrementAndGet();
        SealFlowDto flow = SealFlowDto.builder()
                .flowId(flowId)
                .sealType(request.getSealType())
                .resourceId(request.getResourceId())
                .applicantId(request.getApplicantId())
                .approverId(null)
                .status("PENDING")
                .createdAt(Instant.now())
                .approvedAt(null)
                .build();
        flowStore.put(flowId, flow);
        log.info("发起封存流程: flowId={}, type={}, resource={}", flowId, request.getSealType(), request.getResourceId());
        return ApiResult.ok(flow);
    }

    /**
     * 审批封存流程（详设 §9.1 POST /api/v1/seal/{flowId}/approve）。
     * <p>
     * 审批人批准或驳回。批准后进入可执行状态，驳回则终止。
     *
     * @param flowId      流程 ID
     * @param approverId  审批人 ID
     * @param approved    是否批准
     * @return 统一响应，data 为更新后的 {@link SealFlowDto}
     */
    @PostMapping("/{flowId}/approve")
    public ApiResult<SealFlowDto> approveSeal(
            @PathVariable String flowId,
            @RequestParam String approverId,
            @RequestParam boolean approved) {
        SealFlowDto flow = flowStore.get(flowId);
        if (flow == null) {
            return ApiResult.error(ErrorCode.KEY_NOT_FOUND, "flowId=" + flowId);
        }
        if (flow.getApplicantId().equals(approverId)) {
            return ApiResult.error(ErrorCode.PERMISSION_DENIED, "审批人不能与申请人为同一人");
        }
        SealFlowDto updated = flow.toBuilder()
                .approverId(approverId)
                .status(approved ? "APPROVED" : "REJECTED")
                .approvedAt(Instant.now())
                .build();
        flowStore.put(flowId, updated);
        log.info("封存审批: flowId={}, approved={}, approver={}", flowId, approved, approverId);
        return ApiResult.ok(updated);
    }

    /**
     * 查询封存流程状态（详设 §9.1 GET /api/v1/seal/{flowId}）。
     *
     * @param flowId 流程 ID
     * @return 统一响应，data 为 {@link SealFlowDto}
     */
    @GetMapping("/{flowId}")
    public ApiResult<SealFlowDto> getSealFlow(@PathVariable String flowId) {
        SealFlowDto flow = flowStore.get(flowId);
        if (flow == null) {
            return ApiResult.error(ErrorCode.KEY_NOT_FOUND, "flowId=" + flowId);
        }
        return ApiResult.ok(flow);
    }
}
