package com.infr.audit.sign.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

/**
 * 证书轮换服务（详设 §6.4）
 * <p>
 * 轮换策略：
 * <ul>
 *   <li>例行轮换：365 天周期</li>
 *   <li>泄露即时轮换：检测到私钥泄露立即触发</li>
 *   <li>轮换流程：旧证书 → "轮换中"（宽限 90 天，仅验签）→ "已归档"（长期验签，永不物理删除）</li>
 * </ul>
 * 状态机：Active → Rotating（宽限期 90 天，仅验签）→ Archived（长期验签，永不物理删除）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CertRotationService {

    @Value("${cert.rotation.routine-period-days:365}")
    private int routinePeriodDays;

    @Value("${cert.rotation.grace-period-days:90}")
    private int gracePeriodDays;

    @Value("${cert.rotation.breach-immediate:true}")
    private boolean breachImmediate;

    /**
     * 证书状态枚举
     */
    public enum CertStatus {
        /** 活跃：可用于签名和验签 */
        ACTIVE,
        /** 轮换中：宽限期内，仅验签，不可签名 */
        ROTATING,
        /** 已归档：长期验签，永不物理删除 */
        ARCHIVED,
        /** 已吊销：因泄露等原因被强制吊销 */
        REVOKED
    }

    /**
     * 证书元数据（内存模拟，实际应持久化到数据库）
     */
    public record CertMetadata(
            String certSn,
            LocalDate issueDate,
            LocalDate rotateDate,
            LocalDate archiveDate,
            CertStatus status
    ) {
    }

    /** 证书存储（实际应为数据库表） */
    private final Map<String, CertMetadata> certStore = new HashMap<>();

    /**
     * 例行轮换检查（每日执行）
     * <p>
     * 检查所有 Active 状态的证书，超过 365 天则触发轮换。
     */
    @Scheduled(cron = "0 30 1 * * ?")
    public void routineRotationCheck() {
        log.info("例行证书轮换检查开始: routinePeriodDays={}", routinePeriodDays);

        LocalDate today = LocalDate.now();
        int rotated = 0;

        for (Map.Entry<String, CertMetadata> entry : certStore.entrySet()) {
            CertMetadata cert = entry.getValue();
            if (cert.status() != CertStatus.ACTIVE) {
                continue;
            }

            long ageInDays = ChronoUnit.DAYS.between(cert.issueDate(), today);
            if (ageInDays >= routinePeriodDays) {
                log.info("证书 {} 已使用 {} 天，超过例行轮换周期 {} 天，触发轮换",
                        cert.certSn(), ageInDays, routinePeriodDays);
                rotateCert(cert.certSn());
                rotated++;
            }
        }

        log.info("例行证书轮换检查完成: 共轮换 {} 个证书", rotated);
    }

    /**
     * 泄露即时轮换
     * <p>
     * 检测到私钥泄露时立即调用，旧证书直接标记为 REVOKED。
     *
     * @param certSn 被泄露的证书序列号
     * @param reason 泄露原因
     */
    public void breachRotation(String certSn, String reason) {
        if (!breachImmediate) {
            log.warn("泄露即时轮换未启用，跳过: certSn={}", certSn);
            return;
        }

        log.error("[安全事件] 证书私钥泄露，触发即时轮换: certSn={}, reason={}", certSn, reason);

        CertMetadata cert = certStore.get(certSn);
        if (cert == null) {
            log.warn("证书不存在: certSn={}", certSn);
            return;
        }

        // 旧证书立即吊销
        CertMetadata revoked = new CertMetadata(
                cert.certSn(),
                cert.issueDate(),
                LocalDate.now(),
                null,
                CertStatus.REVOKED
        );
        certStore.put(certSn, revoked);

        // 生成新证书（实际实现：调用 CA 签发新证书，新私钥生成在 HSM 内）
        String newCertSn = generateNewCertSn();
        issueNewCert(newCertSn);

        log.error("[安全事件] 泄露轮换完成: 旧证书 {} → REVOKED, 新证书 {} → ACTIVE", certSn, newCertSn);
    }

    /**
     * 触发证书轮换
     * <p>
     * 旧证书 Active → Rotating（宽限期 90 天，仅验签）
     */
    public void rotateCert(String certSn) {
        CertMetadata cert = certStore.get(certSn);
        if (cert == null) {
            log.warn("证书不存在: certSn={}", certSn);
            return;
        }

        if (cert.status() != CertStatus.ACTIVE) {
            log.warn("证书非 Active 状态，跳过轮换: certSn={}, status={}", certSn, cert.status());
            return;
        }

        // 旧证书 → 轮换中（宽限期内仅验签）
        LocalDate today = LocalDate.now();
        CertMetadata rotating = new CertMetadata(
                cert.certSn(),
                cert.issueDate(),
                today,
                null,
                CertStatus.ROTATING
        );
        certStore.put(certSn, rotating);

        // 生成新证书
        String newCertSn = generateNewCertSn();
        issueNewCert(newCertSn);

        log.info("证书轮换: {} → ROTATING(宽限{}天), 新证书 {} → ACTIVE", certSn, gracePeriodDays, newCertSn);
    }

    /**
     * 宽限期到期检查（每日执行）
     * <p>
     * Rotating 状态超过宽限期（90 天）→ 归档为 Archived（长期验签，永不物理删除）
     */
    @Scheduled(cron = "0 45 1 * * ?")
    public void gracePeriodCheck() {
        log.info("宽限期到期检查开始: gracePeriodDays={}", gracePeriodDays);

        LocalDate today = LocalDate.now();
        int archived = 0;

        for (Map.Entry<String, CertMetadata> entry : certStore.entrySet()) {
            CertMetadata cert = entry.getValue();
            if (cert.status() != CertStatus.ROTATING) {
                continue;
            }

            long rotatingDays = ChronoUnit.DAYS.between(cert.rotateDate(), today);
            if (rotatingDays >= gracePeriodDays) {
                log.info("证书 {} 轮换中已 {} 天，超过宽限期 {} 天，归档",
                        cert.certSn(), rotatingDays, gracePeriodDays);
                archiveCert(cert.certSn());
                archived++;
            }
        }

        log.info("宽限期到期检查完成: 共归档 {} 个证书", archived);
    }

    /**
     * 归档证书
     * <p>
     * Rotating → Archived（长期验签，永不物理删除）
     */
    public void archiveCert(String certSn) {
        CertMetadata cert = certStore.get(certSn);
        if (cert == null) {
            log.warn("证书不存在: certSn={}", certSn);
            return;
        }

        if (cert.status() != CertStatus.ROTATING) {
            log.warn("证书非 Rotating 状态，跳过归档: certSn={}, status={}", certSn, cert.status());
            return;
        }

        CertMetadata archived = new CertMetadata(
                cert.certSn(),
                cert.issueDate(),
                cert.rotateDate(),
                LocalDate.now(),
                CertStatus.ARCHIVED
        );
        certStore.put(certSn, archived);

        log.info("证书归档: {} → ARCHIVED (长期验签，永不物理删除)", certSn);
    }

    /**
     * 签发新证书（实际实现：调用 CA 签发，新私钥在 HSM 内生成）
     */
    private void issueNewCert(String certSn) {
        CertMetadata newCert = new CertMetadata(
                certSn,
                LocalDate.now(),
                null,
                null,
                CertStatus.ACTIVE
        );
        certStore.put(certSn, newCert);
        log.info("新证书签发: {} → ACTIVE", certSn);
    }

    /**
     * 生成新证书序列号
     */
    private String generateNewCertSn() {
        return "CERT-" + System.currentTimeMillis();
    }

    /**
     * 查询证书状态
     */
    public CertStatus getCertStatus(String certSn) {
        CertMetadata cert = certStore.get(certSn);
        return cert != null ? cert.status() : null;
    }

    /**
     * 注册证书（外部签发后注册到本服务）
     */
    public void registerCert(String certSn, LocalDate issueDate) {
        CertMetadata cert = new CertMetadata(certSn, issueDate, null, null, CertStatus.ACTIVE);
        certStore.put(certSn, cert);
        log.info("证书注册: {} → ACTIVE, issueDate={}", certSn, issueDate);
    }
}
