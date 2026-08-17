package com.infr.fs.service.lifecycle;

import com.infr.fs.service.entity.FileItem;
import com.infr.fs.service.mapper.FileItemMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * WORM 迁移调度器（FS 详设 §6.3）
 * <p>
 * 在迁移时间窗口内，按量阈值分批迁移满足保留策略的文件。
 */
@Component
public class WormMigrationScheduler {

    private static final Logger log = LoggerFactory.getLogger(WormMigrationScheduler.class);

    private final FileItemMapper fileItemMapper;
    private final LifecycleService lifecycleService;

    public WormMigrationScheduler(FileItemMapper fileItemMapper, LifecycleService lifecycleService) {
        this.fileItemMapper = fileItemMapper;
        this.lifecycleService = lifecycleService;
    }

    /**
     * 每小时扫描一次，仅窗口内执行迁移。
     */
    @Scheduled(cron = "0 0 * * * *")
    public void migrateBatch() {
        if (!lifecycleService.inWindow()) {
            log.debug("不在 WORM 迁移窗口，跳过");
            return;
        }
        // 迁移已成功且仍未迁移到 WORM 的文件（生产按保留策略过滤）
        List<FileItem> candidates = fileItemMapper.selectList(
                new LambdaQueryWrapper<FileItem>()
                        .eq(FileItem::getStatus, "Success")
                        .ne(FileItem::getStoragePath, "WORM")
                        .last("LIMIT 100"));
        for (FileItem item : candidates) {
            lifecycleService.migrateToWorm(item);
        }
        log.info("WORM 迁移批次完成 count={}", candidates.size());
    }
}
