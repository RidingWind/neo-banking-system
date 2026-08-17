package com.infr.fs.service.gateway;

import com.infr.fs.api.dto.CreateTaskRequest;
import com.infr.fs.api.dto.TaskResponse;
import com.infr.fs.api.dto.TransferOptions;
import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import com.infr.fs.common.idempotency.IdempotencyNormalizer;
import com.infr.fs.common.statecenter.StateCenterClient;
import com.infr.fs.service.audit.AuditService;
import com.infr.fs.service.config.FsProperties;
import com.infr.fs.service.entity.FileItem;
import com.infr.fs.service.entity.TransferRecord;
import com.infr.fs.service.entity.TransferTask;
import com.infr.fs.service.mapper.FileItemMapper;
import com.infr.fs.service.mapper.TransferRecordMapper;
import com.infr.fs.service.mapper.TransferTaskMapper;
import com.infr.fs.service.transfer.ChunkPlanner;
import com.infr.fs.service.transfer.TaskStateMachine;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 任务服务（FS 详设 §二 接口 1-4 / §4.2 幂等）
 * <p>
 * 创建任务核心流程：
 * <ol>
 *   <li>归一化幂等键 idemKey = normalize(req)</li>
 *   <li>INSERT fs_transfer_task UNIQUE(idempotency_key) → 成功进入正常流程</li>
 *   <li>catch UniqueViolation → SELECT existing → 返回 409 DUPLICATE 终态解包</li>
 * </ol>
 */
@Service
public class TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskService.class);

    private final TransferTaskMapper taskMapper;
    private final TransferRecordMapper recordMapper;
    private final FileItemMapper fileItemMapper;
    private final StateCenterClient stateCenter;
    private final AuditService auditService;
    private final FsProperties props;

    public TaskService(TransferTaskMapper taskMapper,
                       TransferRecordMapper recordMapper,
                       FileItemMapper fileItemMapper,
                       StateCenterClient stateCenter,
                       AuditService auditService,
                       FsProperties props) {
        this.taskMapper = taskMapper;
        this.recordMapper = recordMapper;
        this.fileItemMapper = fileItemMapper;
        this.stateCenter = stateCenter;
        this.auditService = auditService;
        this.props = props;
    }

    /**
     * 创建传输任务（幂等）。
     *
     * @return 若幂等命中终态，返回 409 语义的响应（含 existingRecordId/status/result）
     */
    @Transactional
    public TaskResponse createTask(CreateTaskRequest req, String operator, String orgId) {
        // 1) 归一化幂等键
        String idemKey = IdempotencyNormalizer.generateKey(req);

        // 2) 幂等快速查重（辅助，权威为 UNIQUE 索引）
        String existingRecordId = stateCenter.getIdempotentRecord(idemKey);
        if (existingRecordId != null) {
            TransferRecord existing = recordMapper.selectById(existingRecordId);
            if (existing != null && TaskStateMachine.isFinal(existing.getStatus())) {
                return buildDuplicateResponse(existing);
            }
        }

        // 3) 校验参数
        validate(req);

        // 4) 插入任务（UNIQUE 权威）
        TransferTask task = new TransferTask();
        task.setTaskId(UUID.randomUUID().toString().replace("-", ""));
        task.setIdempotencyKey(idemKey);
        task.setBizSystem(req.getBizSystem());
        task.setBizSerialNo(req.getBizSerialNo());
        task.setPriority(req.getPriority() == null ? 5 : req.getPriority());
        task.setDirection(req.getDirection());
        task.setChannelId(req.getChannelId());
        task.setOrgId(orgId);
        task.setStatus(TaskStateMachine.PENDING);
        task.setTransferredBytes(0L);
        task.setTotalBytes(0L);
        task.setChunkSize(resolveChunkSize(req.getOptions()));
        task.setRetryCount(0);
        task.setCreateTime(LocalDateTime.now());
        task.setUpdateTime(LocalDateTime.now());

        try {
            taskMapper.insert(task);
        } catch (DuplicateKeyException e) {
            // 幂等命中（UNIQUE 权威）
            TransferTask existingTask = taskMapper.selectOne(
                    new LambdaQueryWrapper<TransferTask>()
                            .eq(TransferTask::getIdempotencyKey, idemKey));
            if (existingTask != null) {
                TransferRecord existing = recordMapper.selectById(existingTask.getDupRecordId());
                if (existing != null) {
                    return buildDuplicateResponse(existing);
                }
            }
            throw new FsException(ErrorCode.DUPLICATE, "幂等键冲突: " + idemKey);
        }

        // 5) 创建传输记录 + 文件项
        TransferRecord record = createRecord(task, req);
        task.setDupRecordId(record.getRecordId());
        taskMapper.updateById(task);

        List<TaskResponse.FileItemInfo> files = createFileItems(task, req);
        task.setTotalBytes(0L);
        taskMapper.updateById(task);

        // 6) 幂等登记 + 审计
        stateCenter.putIdempotentRecord(idemKey, record.getRecordId());
        auditService.record("CREATE_TASK", operator, record.getRecordId(),
                task.getTaskId(), "{\"file\":\"" + req.getFileName() + "\"}");

        return TaskResponse.builder()
                .taskId(task.getTaskId())
                .recordId(record.getRecordId())
                .status(task.getStatus())
                .files(files)
                .build();
    }

    private void validate(CreateTaskRequest req) {
        if (req.getFileName() == null || req.getFileName().isEmpty()) {
            throw new FsException(ErrorCode.INVALID_ARGUMENT, "fileName 不能为空");
        }
        if (req.getDirection() == null
                || (!req.getDirection().equalsIgnoreCase("UPLOAD")
                && !req.getDirection().equalsIgnoreCase("DOWNLOAD"))) {
            throw new FsException(ErrorCode.INVALID_ARGUMENT, "direction 仅支持 UPLOAD/DOWNLOAD");
        }
    }

    private int resolveChunkSize(TransferOptions options) {
        // 分片大小由服务端默认策略决定（FS 详设 §4.1），客户端不传分片大小
        return (int) props.getDefaultChunkSize();
    }

    private TransferRecord createRecord(TransferTask task, CreateTaskRequest req) {
        TransferRecord rec = new TransferRecord();
        rec.setRecordId(UUID.randomUUID().toString().replace("-", ""));
        rec.setTaskId(task.getTaskId());
        rec.setIdempotencyKey(task.getIdempotencyKey());
        rec.setStatus(TaskStateMachine.PENDING);
        rec.setCreateTime(LocalDateTime.now());
        rec.setUpdateTime(LocalDateTime.now());
        recordMapper.insert(rec);
        return rec;
    }

    private List<TaskResponse.FileItemInfo> createFileItems(TransferTask task, CreateTaskRequest req) {
        List<TaskResponse.FileItemInfo> infos = new ArrayList<>();
        int chunkSize = task.getChunkSize();

        FileItem item = new FileItem();
        item.setFileId(UUID.randomUUID().toString().replace("-", ""));
        item.setTaskId(task.getTaskId());
        item.setFileName(req.getFileName());
        item.setFilePath(req.getFilePath());
        item.setTargetPath(req.getTargetPath());
        item.setSize(0L);
        item.setChunkSize(chunkSize);
        item.setChunkCount(ChunkPlanner.chunkCount(0L, chunkSize));
        item.setStatus("Pending");
        item.setScanStatus("Pending");
        item.setUploadedChunks(0);
        item.setTransferredBytes(0L);
        item.setCreateTime(LocalDateTime.now());
        item.setUpdateTime(LocalDateTime.now());
        fileItemMapper.insert(item);

        infos.add(TaskResponse.FileItemInfo.builder()
                .fileId(item.getFileId())
                .fileName(item.getFileName())
                .size(item.getSize())
                .chunkCount(item.getChunkCount())
                .chunkSize(item.getChunkSize())
                .status(item.getStatus())
                .uploadedChunks(item.getUploadedChunks())
                .build());
        return infos;
    }

    /**
     * 构建 409 DUPLICATE 响应（终态解包）。
     */
    private TaskResponse buildDuplicateResponse(TransferRecord existing) {
        TaskResponse resp = new TaskResponse();
        resp.setRecordId(existing.getRecordId());
        resp.setStatus(existing.getStatus());
        // 语义上表示幂等命中，由 Controller 包装为 409 code=DUPLICATE
        return resp;
    }

    /**
     * 取消任务（仅 Pending/Transferring 可取消）。
     */
    @Transactional
    public void cancelTask(String taskId, String operator) {
        TransferTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new FsException(ErrorCode.TASK_NOT_FOUND, "任务不存在: " + taskId);
        }
        if (TaskStateMachine.isFinal(task.getStatus())) {
            throw new FsException(ErrorCode.TASK_NOT_CANCELLABLE,
                    "任务已终态不可取消: " + task.getStatus());
        }
        String next = TaskStateMachine.transition(task.getStatus(), TaskStateMachine.CANCELLED);
        task.setStatus(next);
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(task);
        auditService.record("CANCEL", operator, task.getDupRecordId(), taskId, "{}");
    }

    /**
     * 查询任务详情。
     */
    public TransferTask getTask(String taskId) {
        TransferTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new FsException(ErrorCode.TASK_NOT_FOUND, "任务不存在: " + taskId);
        }
        return task;
    }

    /**
     * 重试失败任务（Failed/超时 → Retrying → Transferring）。
     */
    @Transactional
    public void retryTask(String taskId, String operator) {
        TransferTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new FsException(ErrorCode.TASK_NOT_FOUND, "任务不存在: " + taskId);
        }
        if (!TaskStateMachine.FAILED.equals(task.getStatus())) {
            throw new FsException(ErrorCode.INVALID_ARGUMENT,
                    "仅 Failed 状态任务可重试，当前: " + task.getStatus());
        }
        String retrying = TaskStateMachine.transition(task.getStatus(), TaskStateMachine.RETRYING);
        task.setStatus(retrying);
        task.setRetryCount(task.getRetryCount() + 1);
        task.setFailReason(null);
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(task);
        // 置回 Transferring（重新调度）
        String transferring = TaskStateMachine.transition(retrying, TaskStateMachine.TRANSFERRING);
        task.setStatus(transferring);
        taskMapper.updateById(task);
        auditService.record("RETRY", operator, task.getDupRecordId(), taskId, "{}");
    }
}
