package com.microgrid.aspect;

import com.microgrid.annotation.RequireRole;
import com.microgrid.common.BusinessException;
import com.microgrid.util.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * 角色权限检查切面
 */
@Slf4j
@Aspect
@Component
@Order(1)
public class RoleCheckAspect {

    @Around("@annotation(com.microgrid.annotation.RequireRole)")
    public Object checkRole(ProceedingJoinPoint joinPoint) throws Throwable {
        // 获取当前用户角色
        String currentRole = UserContext.getRole();
        if (currentRole == null) {
            log.warn("权限检查失败: 用户未登录");
            throw new BusinessException(401, "未登录或登录已过期");
        }

        // 获取方法上的注解
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RequireRole requireRole = method.getAnnotation(RequireRole.class);
        
        if (requireRole == null || requireRole.value().length == 0) {
            return joinPoint.proceed();
        }

        String[] allowedRoles = requireRole.value();
        boolean hasPermission = Arrays.asList(allowedRoles).contains(currentRole);
        
        // ADMIN角色拥有所有权限
        if ("ADMIN".equals(currentRole)) {
            hasPermission = true;
        }

        if (!hasPermission) {
            log.warn("用户{}(角色:{})尝试访问需要{}角色的接口: {}", 
                UserContext.getUsername(), currentRole, Arrays.toString(allowedRoles), 
                method.getName());
            throw new BusinessException(403, "权限不足，需要角色: " + Arrays.toString(allowedRoles));
        }
        
        log.debug("权限检查通过: 用户{}(角色:{})访问{}", 
            UserContext.getUsername(), currentRole, method.getName());
        
        return joinPoint.proceed();
    }
}
