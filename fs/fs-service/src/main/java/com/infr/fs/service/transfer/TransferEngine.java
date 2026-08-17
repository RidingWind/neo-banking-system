package com.infr.fs.service.transfer;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import com.infr.fs.service.entity.ChunkRecord;
import com.infr.fs.service.entity.FileItem;
import com.infr.fs.service.mapper.ChunkRecordMapper;
import com.infr.fs.service.mapper.FileItemMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.infr.fs.service.transfer.ChunkPlanner.ChunkPlan;
import com.infr.fs.service.transfer.ChunkStateMachine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 分片传输引擎（FS 详设 §4.1）
 * <p>
 * 职责：
 * <ul>
 *   <li>接收分片：校验分片号越界、大小、指纹（SM3），落盘并推进分片状态机</li>
 *   <li>全部分片完成后触发合并</li>
 *   <li>合并后校验整体文件指纹</li>
 * </ul>
 */
@Service
public class TransferEngine {

    private static final Logger log = LoggerFactory.getLogger(TransferEngine.class);

    private final ChunkRecordMapper chunkRecordMapper;
    private final FileItemMapper fileItemMapper;
    private final BreakpointResumeService breakpointResume;

    public TransferEngine(ChunkRecordMapper chunkRecordMapper,
                          FileItemMapper fileItemMapper,
                          BreakpointResumeService breakpointResume) {
        this.chunkRecordMapper = chunkRecordMapper;
        this.fileItemMapper = fileItemMapper;
        this.breakpointResume = breakpointResume;
    }

    /**
     * 接收一个分片。
     *
     * @param fileId     文件项 ID
     * @param chunkNo    分片号（1..N）
     * @param data       分片明文数据
     * @param chunkHash  分片指纹（SM3，Base64/Hex）
     * @return 是否为最后一个分片（全部完成后触发合并）
     */
    public boolean receiveChunk(String fileId, int chunkNo, byte[] data, String chunkHash) {
        FileItem item = fileItemMapper.selectById(fileId);
        if (item == null) {
            throw new FsException(ErrorCode.TASK_NOT_FOUND, "文件项不存在: " + fileId);
        }
        int total = ChunkPlanner.chunkCount(item.getSize(), item.getChunkSize());
        if (chunkNo < 1 || chunkNo > total) {
            throw new FsException(ErrorCode.INVALID_CHUNK, "分片号越界: " + chunkNo + "/" + total);
        }
        ChunkPlan plan = ChunkPlanner.planFor(item).get(chunkNo - 1);
        if (data.length != plan.size) {
            throw new FsException(ErrorCode.INVALID_CHUNK,
                    "分片大小不符: expected=" + plan.size + ", actual=" + data.length);
        }
        // 指纹校验（SM3）
        String actualHash = com.infr.fs.common.hashchain.Sm3Util.toHex(
                com.infr.fs.common.hashchain.Sm3Util.hash(data));
        if (!actualHash.equalsIgnoreCase(chunkHash)) {
            throw new FsException(ErrorCode.INVALID_CHUNK, "分片指纹不符");
        }

        // 落盘：生产写入对象存储 / 本地临时目录
        String storagePath = persistChunk(item, chunkNo, data);
        upsertChunk(item, chunkNo, actualHash, storagePath);
        breakpointResume.markChunkDone(fileId, chunkNo);

        // 判断是否全部分片完成
        List<ChunkRecord> all = chunkRecordMapper.selectList(
                new LambdaQueryWrapper<ChunkRecord>()
                        .eq(ChunkRecord::getFileId, fileId));
        long doneCount = all.stream()
                .filter(c -> ChunkStateMachine.DONE.equals(c.getStatus()))
                .count();
        return doneCount == total;
    }

    private void upsertChunk(FileItem item, int chunkNo, String hash, String storagePath) {
        ChunkRecord existing = chunkRecordMapper.selectOne(
                new LambdaQueryWrapper<ChunkRecord>()
                        .eq(ChunkRecord::getFileId, item.getFileId())
                        .eq(ChunkRecord::getChunkNo, chunkNo));
        if (existing == null) {
            ChunkRecord rec = new ChunkRecord();
            rec.setChunkId(UUID.randomUUID().toString().replace("-", ""));
            rec.setFileId(item.getFileId());
            rec.setTaskId(item.getTaskId());
            rec.setChunkNo(chunkNo);
            rec.setChunkHash(hash);
            rec.setStatus(ChunkStateMachine.DONE);
            rec.setStoragePath(storagePath);
            rec.setBitSet(true);
            rec.setCreateTime(LocalDateTime.now());
            rec.setUpdateTime(LocalDateTime.now());
            chunkRecordMapper.insert(rec);
        } else {
            existing.setStatus(ChunkStateMachine.DONE);
            existing.setChunkHash(hash);
            existing.setStoragePath(storagePath);
            existing.setBitSet(true);
            existing.setUpdateTime(LocalDateTime.now());
            chunkRecordMapper.updateById(existing);
        }
    }

    /**
     * 合并分片：将所有 Done 分片按顺序拼接为完整文件（生产流式写入对象存储）。
     * 此处落本地临时目录，返回合并后文件路径。
     */
    public String mergeFile(String fileId) {
        FileItem item = fileItemMapper.selectById(fileId);
        if (item == null) {
            throw new FsException(ErrorCode.TASK_NOT_FOUND, "文件项不存在: " + fileId);
        }
        List<ChunkRecord> done = chunkRecordMapper.selectList(
                new LambdaQueryWrapper<ChunkRecord>()
                        .eq(ChunkRecord::getFileId, fileId)
                        .eq(ChunkRecord::getStatus, ChunkStateMachine.DONE)
                        .orderByAsc(ChunkRecord::getChunkNo));
        int total = ChunkPlanner.chunkCount(item.getSize(), item.getChunkSize());
        if (done.size() != total) {
            throw new FsException(ErrorCode.INVALID_CHUNK,
                    "分片未齐全: done=" + done.size() + "/" + total);
        }
        String merged = persistMerged(item, done);
        item.setStoragePath(merged);
        item.setTransferredBytes(item.getSize());
        item.setStatus("Verifying");
        item.setUpdateTime(LocalDateTime.now());
        fileItemMapper.updateById(item);
        log.info("文件合并完成 fileId={}, totalBytes={}", fileId, item.getSize());
        return merged;
    }

    /** 落盘单个分片（生产替换为对象存储写） */
    private String persistChunk(FileItem item, int chunkNo, byte[] data) {
        java.io.File chunkFile = new java.io.File(
                System.getProperty("java.io.tmpdir"), item.getFileId() + "_" + chunkNo + ".part");
        try (java.io.FileOutputStream fos = new java.io.FileOutputStream(chunkFile)) {
            fos.write(data);
        } catch (Exception e) {
            throw new FsException(ErrorCode.INTERNAL_ERROR, "分片落盘失败", e);
        }
        return chunkFile.getAbsolutePath();
    }

    /** 合并分片到完整文件 */
    private String persistMerged(FileItem item, List<ChunkRecord> done) {
        java.io.File merged = new java.io.File(
                System.getProperty("java.io.tmpdir"), item.getFileId() + ".merged");
        try (java.io.FileOutputStream fos = new java.io.FileOutputStream(merged)) {
            for (ChunkRecord c : done) {
                byte[] buf = java.nio.file.Files.readAllBytes(new java.io.File(c.getStoragePath()).toPath());
                fos.write(buf);
            }
        } catch (Exception e) {
            throw new FsException(ErrorCode.INTERNAL_ERROR, "文件合并失败", e);
        }
        return merged.getAbsolutePath();
    }

    /**
     * 合并后校验整体文件指纹（SM3）。
     *
     * @return 是否匹配
     */
    public boolean verifyFileHash(String fileId) {
        FileItem item = fileItemMapper.selectById(fileId);
        if (item == null || item.getStoragePath() == null) {
            return false;
        }
        try {
            byte[] content = java.nio.file.Files.readAllBytes(
                    new java.io.File(item.getStoragePath()).toPath());
            String actual = com.infr.fs.common.hashchain.Sm3Util.toHex(
                    com.infr.fs.common.hashchain.Sm3Util.hash(content));
            return actual.equalsIgnoreCase(item.getFileHash());
        } catch (Exception e) {
            return false;
        }
    }
}
