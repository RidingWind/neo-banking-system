package com.infr.compliance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.infr.compliance.entity.CryptoPolicy;
import org.apache.ibatis.annotations.Mapper;

/**
 * 策略配置 Mapper（详设 §8.5）
 */
@Mapper
public interface CryptoPolicyMapper extends BaseMapper<CryptoPolicy> {
}
