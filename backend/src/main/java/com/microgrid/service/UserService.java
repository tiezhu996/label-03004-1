package com.microgrid.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.microgrid.common.BusinessException;
import com.microgrid.dto.LoginRequest;
import com.microgrid.dto.LoginResponse;
import com.microgrid.dto.UserDTO;
import com.microgrid.entity.User;
import com.microgrid.mapper.UserMapper;
import com.microgrid.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder;

    public LoginResponse login(LoginRequest request) {
        User user = userMapper.selectOne(
            new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername())
        );
        if (user == null) {
            throw new BusinessException("用户名或密码错误");
        }
        // 简化密码验证，实际应使用BCrypt
        if (!verifyPassword(request.getPassword(), user.getPassword())) {
            throw new BusinessException("用户名或密码错误");
        }
        if (user.getStatus() != 1) {
            throw new BusinessException("账号已被禁用");
        }
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        log.info("用户登录成功: {}", user.getUsername());
        
        LoginResponse response = new LoginResponse();
        response.setToken(token);
        response.setUserId(user.getId());
        response.setUsername(user.getUsername());
        response.setNickname(user.getNickname());
        response.setRole(user.getRole());
        return response;
    }

    private boolean verifyPassword(String rawPassword, String encodedPassword) {
        // 支持BCrypt加密密码验证，同时兼容明文密码（用于初始数据迁移）
        if (encodedPassword.startsWith("$2a$") || encodedPassword.startsWith("$2b$")) {
            // BCrypt加密的密码
            return passwordEncoder.matches(rawPassword, encodedPassword);
        } else {
            // 明文密码（兼容旧数据，首次登录后建议更新为加密密码）
            return rawPassword.equals(encodedPassword);
        }
    }

    public Page<User> list(int page, int size, String username) {
        Page<User> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (username != null && !username.isEmpty()) {
            wrapper.like(User::getUsername, username);
        }
        wrapper.orderByDesc(User::getCreateTime);
        return userMapper.selectPage(pageParam, wrapper);
    }

    public void create(UserDTO dto) {
        // 创建用户时密码必填
        validatePassword(dto.getPassword(), true);
        
        User exists = userMapper.selectOne(
            new LambdaQueryWrapper<User>().eq(User::getUsername, dto.getUsername())
        );
        if (exists != null) {
            throw new BusinessException("用户名已存在");
        }
        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(dto.getNickname());
        user.setRole(dto.getRole());
        user.setStatus(1);
        user.setCreateTime(LocalDateTime.now());
        userMapper.insert(user);
        log.info("创建用户: {}", dto.getUsername());
    }

    public void update(Long id, UserDTO dto) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setNickname(dto.getNickname());
        user.setRole(dto.getRole());
        // 更新时密码可选，非空时才校验和更新
        if (dto.getPassword() != null && !dto.getPassword().isEmpty()) {
            validatePassword(dto.getPassword(), false);
            user.setPassword(passwordEncoder.encode(dto.getPassword()));
        }
        userMapper.updateById(user);
        log.info("更新用户: {}", user.getUsername());
    }

    /**
     * 校验密码格式
     * @param password 密码
     * @param required 是否必填
     */
    private void validatePassword(String password, boolean required) {
        if (password == null || password.isEmpty()) {
            if (required) {
                throw new BusinessException("密码不能为空");
            }
            return;
        }
        if (password.length() < 6 || password.length() > 32) {
            throw new BusinessException("密码长度应在6-32个字符之间");
        }
        if (!password.matches("^(?=.*[a-zA-Z])(?=.*\\d).+$")) {
            throw new BusinessException("密码必须包含字母和数字");
        }
    }

    public void delete(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if ("admin".equals(user.getUsername())) {
            throw new BusinessException("不能删除管理员账号");
        }
        userMapper.deleteById(id);
        log.info("删除用户: {}", user.getUsername());
    }
}
