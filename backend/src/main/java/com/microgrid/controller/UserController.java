package com.microgrid.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.microgrid.annotation.RequireRole;
import com.microgrid.aspect.OpLog;
import com.microgrid.common.Result;
import com.microgrid.dto.UserDTO;
import com.microgrid.entity.User;
import com.microgrid.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    @RequireRole({"ADMIN"})
    public Result<Page<User>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String username) {
        return Result.success(userService.list(page, size, username));
    }

    @PostMapping
    @RequireRole({"ADMIN"})
    @OpLog(value = "创建用户", module = "用户管理")
    public Result<Void> create(@Valid @RequestBody UserDTO dto) {
        userService.create(dto);
        return Result.success();
    }

    @PutMapping("/{id}")
    @RequireRole({"ADMIN"})
    @OpLog(value = "更新用户", module = "用户管理")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody UserDTO dto) {
        userService.update(id, dto);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @RequireRole({"ADMIN"})
    @OpLog(value = "删除用户", module = "用户管理")
    public Result<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return Result.success();
    }
}
