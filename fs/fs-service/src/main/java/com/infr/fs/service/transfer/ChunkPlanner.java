package com.infr.fs.service.transfer;

import com.infr.fs.service.entity.FileItem;

import java.util.ArrayList;
import java.util.List;

/**
 * 分片规划器（FS 详设 §4.1）
 * <p>
 * 根据文件大小与分片大小计算分片列表，并为每个分片分配初始位点信息。
 */
public final class ChunkPlanner {

    private ChunkPlanner() {
    }

    /**
     * 规划分片：计算分片总数与每个分片的字节区间。
     *
     * @param fileSize   文件总大小
     * @param chunkSize  分片大小
     * @return 分片规划（下标从 1 开始）
     */
    public static List<ChunkPlan> plan(long fileSize, int chunkSize) {
        long count = chunkCount(fileSize, chunkSize);
        List<ChunkPlan> plans = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            long start = (long) (i - 1) * chunkSize;
            long end = Math.min(start + chunkSize, fileSize);
            plans.add(new ChunkPlan(i, start, end - start));
        }
        return plans;
    }

    /**
     * 计算分片总数。
     */
    public static int chunkCount(long fileSize, int chunkSize) {
        if (fileSize == 0) {
            return 1; // 空文件仍算一个分片
        }
        return (int) ((fileSize + chunkSize - 1) / chunkSize);
    }

    /**
     * 基于文件项构造分片规划（用于创建分片记录）。
     */
    public static List<ChunkPlan> planFor(FileItem item) {
        return plan(item.getSize(), item.getChunkSize());
    }

    /** 单个分片的规划信息 */
    public static class ChunkPlan {
        public final int chunkNo;
        public final long startOffset;
        public final long size;

        public ChunkPlan(int chunkNo, long startOffset, long size) {
            this.chunkNo = chunkNo;
            this.startOffset = startOffset;
            this.size = size;
        }
    }
}
