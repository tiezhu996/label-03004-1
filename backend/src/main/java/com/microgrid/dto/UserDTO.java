package com.microgrid.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class UserDTO {
    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 20, message = "用户名长度应在3-20个字符之间")
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "用户名只能包含字母、数字和下划线")
    private String username;

    // 密码校验：创建时必填，更新时可选（空表示不修改）
    // 校验逻辑移至Service层处理
    private String password;

    @Size(max = 50, message = "昵称长度不能超过50个字符")
    private String nickname;

    @Pattern(regexp = "^(ADMIN|OPERATOR|VIEWER)$", message = "角色必须是ADMIN、OPERATOR或VIEWER")
    private String role;
}
