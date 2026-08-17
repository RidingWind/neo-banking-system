package com.infr.fs.service.security;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import org.springframework.stereotype.Service;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 四权 RBAC 服务（FS 详设 §6.1）
 * <p>
 * 四权分离：W写（create/upload/cancel/retry）、R查（query/trace）、E导出（export/decrypt）、D封存（seal）。
 * 角色互斥：一个主体只能被授予一个主角色，避免 W+R 权力叠加。
 */
@Service
public class RbacService {

    public static final String ROLE_WRITER = "W";
    public static final String ROLE_READER = "R";
    public static final String ROLE_EXPORTER = "E";
    public static final String ROLE_SEALER = "D";

    private static final Map<Role, Set<Action>> ROLE_ACTIONS = Map.of(
            Role.WRITER, EnumSet.of(Action.CREATE, Action.UPLOAD, Action.CANCEL, Action.RETRY),
            Role.READER, EnumSet.of(Action.QUERY, Action.TRACE),
            Role.EXPORTER, EnumSet.of(Action.EXPORT, Action.DECRYPT),
            Role.SEALER, EnumSet.of(Action.SEAL)
    );

    /** 主体角色登记（生产从 RBAC 库加载） */
    private final ConcurrentHashMap<String, Role> subjectRoles = new ConcurrentHashMap<>();

    /**
     * 校验主体是否具备某动作权限。
     */
    public void check(String subjectId, Action action) {
        Role role = subjectRoles.get(subjectId);
        if (role == null) {
            throw new FsException(ErrorCode.PERMISSION_DENIED, "主体未授权: " + subjectId);
        }
        if (!ROLE_ACTIONS.get(role).contains(action)) {
            throw new FsException(ErrorCode.PERMISSION_DENIED,
                    "主体 " + subjectId + " 角色 " + role + " 无权执行 " + action);
        }
    }

    /**
     * 授予角色（角色互斥：覆盖旧角色）。
     */
    public void grant(String subjectId, Role role) {
        subjectRoles.put(subjectId, role);
    }

    public enum Role {
        WRITER("W"),
        READER("R"),
        EXPORTER("E"),
        SEALER("D");

        public final String code;

        Role(String code) {
            this.code = code;
        }
    }

    public enum Action {
        CREATE, UPLOAD, CANCEL, RETRY,
        QUERY, TRACE,
        EXPORT, DECRYPT,
        SEAL
    }
}
