package com.infr.fs.service.gateway.controller;

import com.infr.fs.api.dto.ApiResp;
import com.infr.fs.api.dto.CancelTaskRequest;
import com.infr.fs.api.dto.CreateTaskRequest;
import com.infr.fs.api.dto.RetryTaskRequest;
import com.infr.fs.api.dto.TaskResponse;
import com.infr.fs.service.gateway.TaskService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 传输任务控制器（FS 详设 §二 接口 1-4）
 * <p>
 * POST /api/v1/transfers/tasks          创建任务（幂等）
 * GET  /api/v1/transfers/tasks/{taskId} 查询任务
 * POST /api/v1/transfers/tasks/{taskId}/cancel 取消
 * POST /api/v1/transfers/tasks/{taskId}/retry  重试
 */
@RestController
@RequestMapping("/api/v1/transfers")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    /**
     * 创建任务（接口 1）。
     * <p>
     * 幂等命中时返回 HTTP 409，code=DUPLICATE，data 携带终态解包（existingRecordId/status/result）。
     */
    @PostMapping("/tasks")
    public ApiResp<TaskResponse> createTask(@Valid @RequestBody CreateTaskRequest req) {
        // 权限上下文由 AuthInterceptor 填充，此处简化取默认操作者
        String operator = "system";
        String orgId = "ORG_DEFAULT";
        TaskResponse resp = taskService.createTask(req, operator, orgId);
        return ApiResp.ok(resp);
    }

    /**
     * 查询任务（接口 2）。
     */
    @GetMapping("/tasks/{taskId}")
    public ApiResp<com.infr.fs.service.entity.TransferTask> getTask(@PathVariable String taskId) {
        return ApiResp.ok(taskService.getTask(taskId));
    }

    /**
     * 取消任务（接口 3）。
     */
    @PostMapping("/tasks/{taskId}/cancel")
    public ApiResp<Void> cancelTask(@PathVariable String taskId,
                                    @RequestBody(required = false) CancelTaskRequest req) {
        taskService.cancelTask(taskId, "system");
        return ApiResp.ok(null);
    }

    /**
     * 重试任务（接口 4）。
     */
    @PostMapping("/tasks/{taskId}/retry")
    public ApiResp<Void> retryTask(@PathVariable String taskId,
                                   @RequestBody(required = false) RetryTaskRequest req) {
        taskService.retryTask(taskId, "system");
        return ApiResp.ok(null);
    }
}
