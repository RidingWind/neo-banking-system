package com.infr.cert.service.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.infr.cert.service.entity.Certificate;
import com.infr.cert.service.mapper.CertificateMapper;
import com.infr.cert.service.service.CertServiceImpl.CertType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 证书到期提醒服务（详设 §4）
 * <p>
 * 到期提醒阈值按证书类型差异化：
 * <ul>
 *   <li>TLS / TLCP：提前 30 天提醒</li>
 *   <li>audit-sign：提前 60 天提醒（审计签名连续性要求更高）</li>
 *   <li>CA：长周期，不参与常规提醒（生产可单独巡检）</li>
 * </ul>
 * 到期提醒用于触发证书轮换（Renewing），避免业务因证书过期中断。
 */
@Slf4j
@Service
@EnableScheduling
@RequiredArgsConstructor
public class CertExpiryReminder {

    /** TLS/TLCP 提前提醒天数 */
    private static final int TLS_TLCP_LEAD_DAYS = 30;
    /** audit-sign 提前提醒天数 */
    private static final int AUDIT_SIGN_LEAD_DAYS = 60;

    private final CertificateMapper certificateMapper;

    /**
     * 每日定时扫描即将到期证书并记录提醒日志（生产可对接通知中心/工单）
     */
    @Scheduled(cron = "${cert.reminder.cron:0 0 2 * * ?}")
    public void scanExpiringCerts() {
        LocalDateTime now = LocalDateTime.now();

        // 查找未来即将到期（仍 Active）的证书
        List<Certificate> activeCerts = certificateMapper.selectList(
                new LambdaQueryWrapper<Certificate>()
                        .eq(Certificate::getStatus, CertStateMachine.CertStatus.ACTIVE.value()));

        int reminderCount = 0;
        for (Certificate cert : activeCerts) {
            int leadDays = leadDays(cert.getType());
            LocalDateTime remindBefore = cert.getValidTo().minusDays(leadDays);
            if (!now.isBefore(remindBefore) && now.isBefore(cert.getValidTo())) {
                log.warn("证书到期提醒: certId={}, certSn={}, type={}, validTo={}, leadDays={}",
                        cert.getCertId(), cert.getCertSn(), cert.getType(), cert.getValidTo(), leadDays);
                reminderCount++;
            }
        }

        if (reminderCount > 0) {
            log.info("证书到期提醒完成: 共 {} 张证书即将到期", reminderCount);
        }
    }

    /**
     * 计算某证书类型的提醒提前天数
     */
    public int leadDays(String type) {
        CertType certType = CertType.from(type);
        return switch (certType) {
            case TLS, TLCP -> TLS_TLCP_LEAD_DAYS;   // 提前 30 天
            case AUDIT_SIGN -> AUDIT_SIGN_LEAD_DAYS; // 提前 60 天
            case CA -> Integer.MAX_VALUE;            // CA 长周期，不参与常规提醒
        };
    }
}
