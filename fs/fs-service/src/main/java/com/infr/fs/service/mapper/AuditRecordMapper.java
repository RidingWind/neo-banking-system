package com.infr.fs.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.infr.fs.service.entity.AuditRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AuditRecordMapper extends BaseMapper<AuditRecord> {
}
