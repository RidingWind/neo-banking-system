package com.infr.fs.service.scheduler;

import java.util.Comparator;
import java.util.concurrent.PriorityBlockingQueue;

/**
 * 优先级队列（FS 详设 §4.1）
 * <p>
 * 任务按 priority（1-10，数值小优先级高）出队，同优先级按创建时间先到先服务。
 */
public class PriorityQueue {

    private final PriorityBlockingQueue<SchedulableTask> queue;

    public PriorityQueue() {
        this.queue = new PriorityBlockingQueue<>(16,
                Comparator.comparingInt(SchedulableTask::priority)
                        .thenComparingLong(SchedulableTask::createTime));
    }

    public void push(String taskId, int priority, long createTime) {
        queue.offer(new SchedulableTask(taskId, priority, createTime));
    }

    public SchedulableTask poll() {
        return queue.poll();
    }

    public int size() {
        return queue.size();
    }

    public boolean isEmpty() {
        return queue.isEmpty();
    }

    /** 可调度任务 */
    public record SchedulableTask(String taskId, int priority, long createTime) {
    }
}
