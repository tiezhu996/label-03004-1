package com.microgrid.common;

import lombok.Getter;

/**
 * 错误码枚举
 * 错误码规则：
 * - 1xxxx: 认证授权相关
 * - 2xxxx: 参数校验相关
 * - 3xxxx: 业务逻辑相关
 * - 4xxxx: 设备控制相关
 * - 5xxxx: 系统内部错误
 */
@Getter
public enum ErrorCode {

    // ==================== 成功 ====================
    SUCCESS(200, "操作成功"),

    // ==================== 1xxxx 认证授权相关 ====================
    AUTH_FAILED(10001, "认证失败"),
    TOKEN_INVALID(10002, "无效的访问令牌"),
    TOKEN_EXPIRED(10003, "访问令牌已过期"),
    ACCESS_DENIED(10004, "无权限访问"),
    USER_NOT_FOUND(10005, "用户不存在"),
    PASSWORD_ERROR(10006, "密码错误"),
    ACCOUNT_DISABLED(10007, "账户已禁用"),
    ACCOUNT_LOCKED(10008, "账户已锁定"),
    LOGIN_REQUIRED(10009, "请先登录"),

    // ==================== 2xxxx 参数校验相关 ====================
    PARAM_ERROR(20001, "参数错误"),
    PARAM_MISSING(20002, "缺少必要参数"),
    PARAM_TYPE_ERROR(20003, "参数类型错误"),
    PARAM_FORMAT_ERROR(20004, "参数格式错误"),
    PARAM_RANGE_ERROR(20005, "参数超出有效范围"),
    DATA_NOT_FOUND(20006, "数据不存在"),
    DATA_DUPLICATE(20007, "数据已存在"),
    DATA_INVALID(20008, "数据无效"),

    // ==================== 3xxxx 业务逻辑相关 ====================
    BUSINESS_ERROR(30001, "业务处理失败"),
    OPERATION_NOT_ALLOWED(30002, "当前状态不允许此操作"),
    RESOURCE_BUSY(30003, "资源正忙，请稍后重试"),
    QUOTA_EXCEEDED(30004, "配额已用尽"),
    DEPENDENCY_ERROR(30005, "依赖服务异常"),

    // ==================== 4xxxx 设备控制相关 ====================
    DEVICE_NOT_FOUND(40001, "设备不存在"),
    DEVICE_OFFLINE(40002, "设备离线"),
    DEVICE_BUSY(40003, "设备正忙"),
    DEVICE_ERROR(40004, "设备故障"),
    CONTROL_FAILED(40005, "控制指令执行失败"),
    SOC_LIMIT_EXCEEDED(40006, "SOC超出限制范围"),
    POWER_LIMIT_EXCEEDED(40007, "功率超出限制范围"),
    GRID_MODE_ERROR(40008, "电网模式切换失败"),
    LOAD_SHEDDING_FAILED(40009, "负载切除失败"),
    BATTERY_UNAVAILABLE(40010, "储能系统不可用"),

    // ==================== 5xxxx 系统内部错误 ====================
    SYSTEM_ERROR(50001, "系统内部错误"),
    DATABASE_ERROR(50002, "数据库操作失败"),
    NETWORK_ERROR(50003, "网络通信失败"),
    CONFIG_ERROR(50004, "配置错误"),
    SERVICE_UNAVAILABLE(50005, "服务暂时不可用"),
    TIMEOUT_ERROR(50006, "操作超时"),
    UNKNOWN_ERROR(50099, "未知错误");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    /**
     * 根据错误码获取枚举
     */
    public static ErrorCode fromCode(int code) {
        for (ErrorCode errorCode : values()) {
            if (errorCode.getCode() == code) {
                return errorCode;
            }
        }
        return UNKNOWN_ERROR;
    }

    /**
     * 判断是否为成功状态
     */
    public boolean isSuccess() {
        return this == SUCCESS;
    }

    /**
     * 判断是否为认证相关错误
     */
    public boolean isAuthError() {
        return code >= 10001 && code < 20000;
    }

    /**
     * 判断是否为参数校验错误
     */
    public boolean isParamError() {
        return code >= 20001 && code < 30000;
    }

    /**
     * 判断是否为业务逻辑错误
     */
    public boolean isBusinessError() {
        return code >= 30001 && code < 40000;
    }

    /**
     * 判断是否为设备控制错误
     */
    public boolean isDeviceError() {
        return code >= 40001 && code < 50000;
    }

    /**
     * 判断是否为系统内部错误
     */
    public boolean isSystemError() {
        return code >= 50001;
    }
}
