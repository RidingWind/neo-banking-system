package com.infr.fs.common.idempotency;

import java.text.Normalizer;

/**
 * 幂等键归一化函数（FS 详设 §4.2, PRD D4 / SD §3.2）
 * <p>
 * 归一化规则：
 * <pre>
 * normalize(req):
 *     biz   = NFC(req.bizSystem).strip().toLowerCase()
 *     fname = NFC(req.fileName).strip().toLowerCase()
 *     sn    = req.bizSerialNo                              // 原样保留（保语义，区分大小写）
 *     path  = NFC(req.targetPath).strip().toLowerCase()
 *     return join("|", biz, sn, fname, path)               // 提交期幂等键（不含内容指纹）
 * </pre>
 * <p>
 * 幂等判定流程（UNIQUE 索引为最终权威，A-2）：
 * <ol>
 *   <li>计算 idemKey = normalize(req)</li>
 *   <li>INSERT ... UNIQUE(idempotency_key) → 成功则正常处理</li>
 *   <li>catch UniqueViolation → SELECT existing → 返回 409 DUPLICATE</li>
 * </ol>
 */
public final class IdempotencyNormalizer {

    private static final String DELIMITER = "|";

    private IdempotencyNormalizer() {
    }

    /**
     * 归一化字符串：NFC 规范化 + 去首尾空白 + 转小写
     */
    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        return Normalizer.normalize(input, Normalizer.Form.NFC)
                .strip()
                .toLowerCase();
    }

    /**
     * 生成幂等键（FS 详设 §4.2）
     *
     * @param bizSystem  业务系统标识
     * @param bizSerialNo 业务流水号（原样保留，区分大小写）
     * @param fileName   文件名
     * @param targetPath 目标路径
     * @return 归一化后的幂等键字符串
     */
    public static String generateKey(String bizSystem, String bizSerialNo,
                                     String fileName, String targetPath) {
        String biz = normalize(bizSystem);
        String fname = normalize(fileName);
        String sn = bizSerialNo != null ? bizSerialNo : ""; // 原样保留
        String path = normalize(targetPath);

        return String.join(DELIMITER, biz, sn, fname, path);
    }

    /**
     * 生成幂等键（基于 CreateTaskRequest 字段）
     */
    public static String generateKey(com.infr.fs.api.dto.CreateTaskRequest req) {
        return generateKey(req.getBizSystem(), req.getBizSerialNo(),
                req.getFileName(), req.getTargetPath());
    }
}
