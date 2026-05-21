package com.bupt.charging.service;

import com.bupt.charging.entity.User;
import com.bupt.charging.entity.UserRole;
import com.bupt.charging.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * UserService 单元测试 — 用户管理与注册
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("UserService — 用户管理服务")
class UserServiceTest {

    @Mock private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    private User owner;
    private User admin;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(1L);
        owner.setUsername("owner1");
        owner.setPassword("hashedPassword");
        owner.setName("张三");
        owner.setPhone("13800138000");
        owner.setRole(UserRole.OWNER);

        admin = new User();
        admin.setId(2L);
        admin.setUsername("admin1");
        admin.setPassword("adminPass");
        admin.setName("管理员");
        admin.setPhone("13900139000");
        admin.setRole(UserRole.ADMIN);
    }

    // ── findByUsername ──

    @Test
    @DisplayName("findByUsername — 找到返回用户")
    void findByUsername_Found_ReturnsUser() {
        when(userRepository.findByUsername("owner1")).thenReturn(Optional.of(owner));

        Optional<User> result = userService.findByUsername("owner1");

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("张三");
        assertThat(result.get().getRole()).isEqualTo(UserRole.OWNER);
    }

    @Test
    @DisplayName("findByUsername — 未找到返回空 Optional")
    void findByUsername_NotFound_ReturnsEmpty() {
        when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());

        Optional<User> result = userService.findByUsername("nobody");

        assertThat(result).isEmpty();
    }

    // ── findById ──

    @Test
    @DisplayName("findById — 委托 repository")
    void findById_DelegatesToRepository() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));

        Optional<User> result = userService.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(1L);
    }

    // ── findByRole ──

    @Test
    @DisplayName("findByRole — 返回指定角色用户列表")
    void findByRole_ReturnsUsersByRole() {
        when(userRepository.findByRole(UserRole.OWNER)).thenReturn(List.of(owner));

        List<User> result = userService.findByRole(UserRole.OWNER);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getRole()).isEqualTo(UserRole.OWNER);
    }

    // ── existsByUsername ──

    @Test
    @DisplayName("existsByUsername — 存在返回 true")
    void existsByUsername_Exists_ReturnsTrue() {
        when(userRepository.existsByUsername("owner1")).thenReturn(true);

        boolean result = userService.existsByUsername("owner1");

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("existsByUsername — 不存在返回 false")
    void existsByUsername_NotExists_ReturnsFalse() {
        when(userRepository.existsByUsername("new_user")).thenReturn(false);

        boolean result = userService.existsByUsername("new_user");

        assertThat(result).isFalse();
    }

    // ── register ──

    @Test
    @DisplayName("register — 注册新用户并保存")
    void register_CreatesAndSavesUser() {
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = userService.register("new_owner", "encoded123", "李四",
                "13700137000", UserRole.OWNER);

        assertThat(result).isNotNull();
        assertThat(result.getUsername()).isEqualTo("new_owner");
        assertThat(result.getPassword()).isEqualTo("encoded123");
        assertThat(result.getName()).isEqualTo("李四");
        assertThat(result.getPhone()).isEqualTo("13700137000");
        assertThat(result.getRole()).isEqualTo(UserRole.OWNER);
        verify(userRepository).save(any(User.class));
    }

    // ── save ──

    @Test
    @DisplayName("save — 保存用户委托 repository")
    void save_DelegatesToRepository() {
        when(userRepository.save(any(User.class))).thenReturn(owner);

        User result = userService.save(owner);

        assertThat(result).isEqualTo(owner);
        verify(userRepository).save(owner);
    }
}
