package com.infr.fs.service.virus;

import com.infr.fs.service.entity.FileItem;
import com.infr.fs.service.mapper.FileItemMapper;
import com.infr.fs.service.config.KafkaConfig;
import com.infr.fs.service.config.FsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

/**
 * 病毒扫描 Worker（FS 详设 §4.4）
 * <p>
 * 监听 fs.virus.scan topic，扫描完成后推进扫描状态机：
 * Pending → Scanning → Clean / Infected。
 * <p>
 * 扫描引擎为适配器抽象，生产接入 ClamAV / 自研扫描服务。
 */
@Service
public class VirusScanWorker {

    private static final Logger log = LoggerFactory.getLogger(VirusScanWorker.class);

    private final FileItemMapper fileItemMapper;
    private final FsProperties props;

    public VirusScanWorker(FileItemMapper fileItemMapper, FsProperties props) {
        this.fileItemMapper = fileItemMapper;
        this.props = props;
    }

    @KafkaListener(topics = KafkaConfig.TOPIC_VIRUS_SCAN, groupId = "fs-virus-scan")
    public void onScanTask(String fileId) {
        FileItem item = fileItemMapper.selectById(fileId);
        if (item == null) {
            log.warn("病毒扫描：文件项不存在 fileId={}", fileId);
            return;
        }
        // 状态：Pending → Scanning
        item.setScanStatus(ScanStateMachine.transition(item.getScanStatus(), ScanStateMachine.SCANNING));
        fileItemMapper.updateById(item);

        // 执行扫描（适配器，此处模拟：无病毒即 Clean）
        boolean clean = scanFile(item);
        String next = clean ? ScanStateMachine.CLEAN : ScanStateMachine.INFECTED;
        item.setScanStatus(ScanStateMachine.transition(item.getScanStatus(), next));
        if (!clean) {
            item.setStatus("Infected");
        }
        fileItemMapper.updateById(item);
        log.info("病毒扫描完成 fileId={}, scanStatus={}", fileId, item.getScanStatus());
    }

    private boolean scanFile(FileItem item) {
        // 生产接入 ClamAV 等扫描引擎
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return true; // 默认干净
    }
}
