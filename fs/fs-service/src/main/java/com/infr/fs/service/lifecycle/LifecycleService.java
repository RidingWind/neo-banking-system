package com.infr.fs.service.lifecycle;

import com.infr.fs.service.entity.FileItem;
import com.infr.fs.service.mapper.FileItemMapper;
import com.infr.fs.service.config.FsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalTime;

/**
 * 生命周期服务（FS 详设 §6.3 WORM 迁移）
 * <p>
 * 满足保留策略的传输文件迁移到 WORM 存储（不可变），
 * 迁移过程幂等（已迁移不重复迁移）。
 */
@Service
public class LifecycleService {

    private static final Logger log = LoggerFactory.getLogger(LifecycleService.class);

    private final FileItemMapper fileItemMapper;
    private final FsProperties props;

    public LifecycleService(FileItemMapper fileItemMapper, FsProperties props) {
        this.fileItemMapper = fileItemMapper;
        this.props = props;
    }

    /**
     * 判断是否处于迁移时间窗口。
     */
    public boolean inWindow() {
        LocalTime now = LocalTime.now(java.time.ZoneOffset.UTC);
        LocalTime start = LocalTime.parse(props.getWorm().getWindowStart());
        LocalTime end = LocalTime.parse(props.getWorm().getWindowEnd());
        if (start.isBefore(end)) {
            return !now.isBefore(start) && now.isBefore(end);
        }
        // 跨午夜窗口
        return !now.isBefore(start) || now.isBefore(end);
    }

    /**
     * 迁移单个文件到 WORM。
     *
     * @param item 文件项
     * @return 是否已迁移
     */
    public boolean migrateToWorm(FileItem item) {
        if ("WORM".equals(item.getStoragePath())) {
            return true; // 幂等：已迁移
        }
        // 生产：复制对象到 WORM 桶并开启对象锁（Object Lock / 合规保留）
        item.setStoragePath("WORM");
        item.setUpdateTime(java.time.LocalDateTime.now());
        fileItemMapper.updateById(item);
        log.info("文件迁移 WORM fileId={}", item.getFileId());
        return true;
    }
}
