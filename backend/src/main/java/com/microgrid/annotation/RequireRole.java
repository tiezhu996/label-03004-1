package com.microgrid.annotation;

import java.lang.annotation.*;

/**
 * 角色权限注解
 * 用于标注需要特定角色才能访问的接口
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireRole {
    /**
     * 允许访问的角色列表
     * ADMIN - 管理员，拥有所有权限
     * OPERATOR - 操作员，拥有操作权限但无管理权限
     */
    String[] value() default {};
}
