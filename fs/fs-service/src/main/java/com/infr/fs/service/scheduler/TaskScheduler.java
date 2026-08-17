package com.infr.fs.service.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 任务调度器（FS 详设 §4.1）
 * <p>
 * 从优先级队列取出 Pending/Transferring 任务，交给传输引擎执行。
 * 定时扫描超时/重试任务。
 */
@Service
public class TaskScheduler {

    private static final Logger log = LoggerFactory.getLogger(TaskScheduler.class);

    private final PriorityQueue priorityQueue = new PriorityQueue();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "fs-task-scheduler");
        t.setDaemon(true);
        return t;
    });

    public TaskScheduler() {
        startPolling();
    }

    /**
     * 提交任务到调度队列。
     */
    public void submit(String taskId, int priority, long createTime) {
        priorityQueue.push(taskId, priority, createTime);
    }

    private void startPolling() {
        scheduler.scheduleWithFixedDelay(this::drain, 1, 2, TimeUnit.SECONDS);
    }

    private void drain() {
        while (true) {
            PriorityQueue.SchedulableTask task = priorityQueue.poll();
            if (task == null) {
                return;
            }
            // 简化：分发到传输引擎执行（此处仅记录，生产由 TransferEngine 消费）
            log.info("调度任务 taskId={}, priority={}", task.taskId(), task.priority());
        }
    }

    /**
     * 启动定时扫描：超时任务、重试任务等。
     */
    public void startScanning() {
        // 生产：扫描 DB 中超时任务（CHUNK_TIMEOUT）并触发状态机
    }
}
