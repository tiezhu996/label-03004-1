package com.microgrid.service;

import com.microgrid.entity.OperationLog;
import com.microgrid.mapper.OperationLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 审计日志服务
 * 记录系统关键操作的审计日志
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final OperationLogMapper operationLogMapper;

    /**
     * 审计日志级别
     */
    public enum AuditLevel {
        INFO,       // 普通操作
        IMPORTANT,  // 重要操作
        CRITICAL    // 关键操作（安全相关）
    }

    /**
     * 审计日志类型
     */
    public enum AuditType {
        LOGIN,          // 登录
        LOGOUT,         // 登出
        USER_MANAGE,    // 用户管理
        DEVICE_CONTROL, // 设备控制
        STRATEGY_CHANGE,// 策略变更
        GRID_OPERATION, // 电网操作
        SYSTEM_CONFIG,  // 系统配置
        DATA_EXPORT,    // 数据导出
        ALARM_HANDLE    // 告警处理
    }

    /**
     * 记录审计日志（异步）
     */
    @Async
    public void logAudit(String username, AuditType type, AuditLevel level, 
                         String action, String detail, String ip) {
        try {
            OperationLog auditLog = new OperationLog();
            auditLog.setUsername(username);
            auditLog.setModule(type.name());
            auditLog.setOperation(action);
            auditLog.setDetail(formatAuditDetail(level, detail));
            auditLog.setIp(ip);
            auditLog.setCreateTime(LocalDateTime.now());
            
            operationLogMapper.insert(auditLog);
            
            // 关键操作额外记录到日志文件
            if (level == AuditLevel.CRITICAL) {
                log.warn("[AUDIT-CRITICAL] User={}, Type={}, Action={}, Detail={}, IP={}", 
                    username, type, action, detail, ip);
            } else if (level == AuditLevel.IMPORTANT) {
                log.info("[AUDIT-IMPORTANT] User={}, Type={}, Action={}, IP={}", 
                    username, type, action, ip);
            }
        } catch (Exception e) {
            log.error("审计日志记录失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 记录登录审计
     */
    public void logLogin(String username, boolean success, String ip, String reason) {
        AuditLevel level = success ? AuditLevel.INFO : AuditLevel.IMPORTANT;
        String action = success ? "登录成功" : "登录失败";
        String detail = success ? "用户登录系统" : "登录失败原因: " + reason;
        logAudit(username, AuditType.LOGIN, level, action, detail, ip);
    }

    /**
     * 记录登出审计
     */
    public void logLogout(String username, String ip) {
        logAudit(username, AuditType.LOGOUT, AuditLevel.INFO, "用户登出", "用户主动登出系统", ip);
    }

    /**
     * 记录用户管理操作
     */
    public void logUserManage(String operator, String action, String targetUser, String ip) {
        String detail = String.format("操作用户: %s, 目标用户: %s", operator, targetUser);
        logAudit(operator, AuditType.USER_MANAGE, AuditLevel.IMPORTANT, action, detail, ip);
    }

    /**
     * 记录设备控制操作
     */
    public void logDeviceControl(String username, String deviceType, Long deviceId, 
                                  String action, String ip) {
        String detail = String.format("设备类型: %s, 设备ID: %d", deviceType, deviceId);
        logAudit(username, AuditType.DEVICE_CONTROL, AuditLevel.IMPORTANT, action, detail, ip);
    }

    /**
     * 记录策略变更
     */
    public void logStrategyChange(String username, String strategyName, String action, String ip) {
        String detail = String.format("策略名称: %s", strategyName);
        logAudit(username, AuditType.STRATEGY_CHANGE, AuditLevel.CRITICAL, action, detail, ip);
    }

    /**
     * 记录电网操作
     */
    public void logGridOperation(String username, String action, String detail, String ip) {
        logAudit(username, AuditType.GRID_OPERATION, AuditLevel.CRITICAL, action, detail, ip);
    }

    /**
     * 记录系统配置变更
     */
    public void logSystemConfig(String username, String configType, String action, String ip) {
        String detail = String.format("配置类型: %s", configType);
        logAudit(username, AuditType.SYSTEM_CONFIG, AuditLevel.CRITICAL, action, detail, ip);
    }

    /**
     * 记录数据导出
     */
    public void logDataExport(String username, String dataType, String ip) {
        String detail = String.format("导出数据类型: %s", dataType);
        logAudit(username, AuditType.DATA_EXPORT, AuditLevel.IMPORTANT, "数据导出", detail, ip);
    }

    /**
     * 记录告警处理
     */
    public void logAlarmHandle(String username, Long alarmId, String action, String ip) {
        String detail = String.format("告警ID: %d", alarmId);
        logAudit(username, AuditType.ALARM_HANDLE, AuditLevel.INFO, action, detail, ip);
    }

    /**
     * 格式化审计详情
     */
    private String formatAuditDetail(AuditLevel level, String detail) {
        return String.format("[%s] %s", level.name(), detail);
    }
}
