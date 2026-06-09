package com.microgrid.aspect;

import com.microgrid.entity.OperationLog;
import com.microgrid.mapper.OperationLogMapper;
import com.microgrid.util.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Parameter;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private final OperationLogMapper operationLogMapper;

    @Around("@annotation(opLog)")
    public Object around(ProceedingJoinPoint point, OpLog opLog) throws Throwable {
        long startTime = System.currentTimeMillis();
        Object result = point.proceed();
        long costTime = System.currentTimeMillis() - startTime;

        try {
            saveLog(point, opLog, costTime);
        } catch (Exception e) {
            log.error("保存操作日志失败", e);
        }
        return result;
    }

    private void saveLog(ProceedingJoinPoint point, OpLog opLog, long costTime) {
        MethodSignature signature = (MethodSignature) point.getSignature();
        OperationLog logEntity = new OperationLog();
        logEntity.setUserId(UserContext.getUserId());
        logEntity.setUsername(UserContext.getUsername());
        logEntity.setOperation(opLog.value());
        logEntity.setModule(opLog.module());
        logEntity.setDetail(buildDetailString(signature, point.getArgs()));
        logEntity.setCreateTime(LocalDateTime.now());

        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            logEntity.setIp(getIpAddress(request));
        }
        operationLogMapper.insert(logEntity);
        log.info("操作日志: {} - {} - {}ms", opLog.module(), opLog.value(), costTime);
    }

    private String buildDetailString(MethodSignature signature, Object[] args) {
        if (args == null || args.length == 0) {
            return "";
        }
        Parameter[] parameters = signature.getMethod().getParameters();
        Map<String, String> details = new LinkedHashMap<>();
        
        for (int i = 0; i < args.length && i < parameters.length; i++) {
            String paramName = parameters[i].getName();
            Object arg = args[i];
            String value = formatArgValue(paramName, arg);
            if (value != null) {
                details.put(getParamLabel(paramName), value);
            }
        }
        
        if (details.isEmpty()) {
            return "";
        }
        
        StringBuilder sb = new StringBuilder();
        details.forEach((k, v) -> {
            if (sb.length() > 0) sb.append(", ");
            sb.append(k).append(": ").append(v);
        });
        return sb.toString();
    }

    private String formatArgValue(String paramName, Object arg) {
        if (arg == null) {
            return null;
        }
        if (arg instanceof Boolean) {
            boolean val = (Boolean) arg;
            if ("enabled".equals(paramName)) {
                return val ? "启用" : "禁用";
            }
            return val ? "是" : "否";
        }
        if (arg instanceof Number) {
            return arg.toString();
        }
        if (arg instanceof String) {
            String str = (String) arg;
            if ("mode".equals(paramName)) {
                return "GRID_CONNECTED".equals(str) ? "并网模式" : 
                       "ISLANDED".equals(str) ? "离网模式" : str;
            }
            if ("status".equals(paramName)) {
                return "ON".equals(str) ? "开启" : "OFF".equals(str) ? "关闭" : str;
            }
            return str;
        }
        // 对于复杂对象，返回类名
        return arg.getClass().getSimpleName();
    }

    private String getParamLabel(String paramName) {
        return switch (paramName) {
            case "id" -> "ID";
            case "enabled" -> "状态";
            case "mode" -> "模式";
            case "power" -> "功率(kW)";
            case "status" -> "开关";
            case "dto" -> "数据";
            case "config" -> "配置";
            default -> paramName;
        };
    }

    private String getIpAddress(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}
