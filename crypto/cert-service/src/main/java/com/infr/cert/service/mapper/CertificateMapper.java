package com.infr.cert.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.infr.cert.service.entity.Certificate;
import org.apache.ibatis.annotations.Mapper;

/**
 * 证书 Mapper（详设 §8.3）
 */
@Mapper
public interface CertificateMapper extends BaseMapper<Certificate> {
}
