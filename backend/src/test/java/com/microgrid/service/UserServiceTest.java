package com.microgrid.service;

import com.microgrid.common.BusinessException;
import com.microgrid.dto.LoginRequest;
import com.microgrid.dto.LoginResponse;
import com.microgrid.entity.User;
import com.microgrid.mapper.UserMapper;
import com.microgrid.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("用户服务单元测试")
class UserServiceTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private BCryptPasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setUsername("admin");
        testUser.setPassword("$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iAt6Z5EH"); // BCrypt encoded
        testUser.setNickname("管理员");
        testUser.setRole("ADMIN");
        testUser.setStatus(1);
    }

    @Test
    @DisplayName("使用BCrypt加密密码登录成功")
    void testLoginWithBCryptPassword() {
        LoginRequest request = new LoginRequest();
        request.setUsername("admin");
        request.setPassword("admin123");

        when(userMapper.selectOne(any())).thenReturn(testUser);
        when(passwordEncoder.matches("admin123", testUser.getPassword())).thenReturn(true);
        when(jwtUtil.generateToken(any(), any(), any())).thenReturn("test-token");

        LoginResponse response = userService.login(request);

        assertNotNull(response);
        assertEquals("test-token", response.getToken());
        assertEquals("admin", response.getUsername());
    }

    @Test
    @DisplayName("使用明文密码登录成功（兼容旧数据）")
    void testLoginWithPlainPassword() {
        testUser.setPassword("admin123"); // 明文密码
        
        LoginRequest request = new LoginRequest();
        request.setUsername("admin");
        request.setPassword("admin123");

        when(userMapper.selectOne(any())).thenReturn(testUser);
        when(jwtUtil.generateToken(any(), any(), any())).thenReturn("test-token");

        LoginResponse response = userService.login(request);

        assertNotNull(response);
        assertEquals("test-token", response.getToken());
    }

    @Test
    @DisplayName("密码错误登录失败")
    void testLoginWithWrongPassword() {
        LoginRequest request = new LoginRequest();
        request.setUsername("admin");
        request.setPassword("wrongpassword");

        when(userMapper.selectOne(any())).thenReturn(testUser);
        when(passwordEncoder.matches("wrongpassword", testUser.getPassword())).thenReturn(false);

        assertThrows(BusinessException.class, () -> userService.login(request));
    }

    @Test
    @DisplayName("用户不存在登录失败")
    void testLoginUserNotFound() {
        LoginRequest request = new LoginRequest();
        request.setUsername("nonexistent");
        request.setPassword("password");

        when(userMapper.selectOne(any())).thenReturn(null);

        assertThrows(BusinessException.class, () -> userService.login(request));
    }

    @Test
    @DisplayName("账号被禁用登录失败")
    void testLoginDisabledUser() {
        testUser.setStatus(0);
        testUser.setPassword("admin123");
        
        LoginRequest request = new LoginRequest();
        request.setUsername("admin");
        request.setPassword("admin123");

        when(userMapper.selectOne(any())).thenReturn(testUser);

        assertThrows(BusinessException.class, () -> userService.login(request));
    }
}
