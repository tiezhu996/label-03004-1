package com.microgrid.util;

import lombok.Data;

@Data
public class UserContext {
    private static final ThreadLocal<UserInfo> CONTEXT = new ThreadLocal<>();

    @Data
    public static class UserInfo {
        private Long userId;
        private String username;
        private String role;
    }

    public static void set(Long userId, String username, String role) {
        UserInfo info = new UserInfo();
        info.setUserId(userId);
        info.setUsername(username);
        info.setRole(role);
        CONTEXT.set(info);
    }

    public static UserInfo get() {
        return CONTEXT.get();
    }

    public static Long getUserId() {
        UserInfo info = CONTEXT.get();
        return info != null ? info.getUserId() : null;
    }

    public static String getUsername() {
        UserInfo info = CONTEXT.get();
        return info != null ? info.getUsername() : null;
    }

    public static String getRole() {
        UserInfo info = CONTEXT.get();
        return info != null ? info.getRole() : null;
    }

    public static void clear() {
        CONTEXT.remove();
    }
}
