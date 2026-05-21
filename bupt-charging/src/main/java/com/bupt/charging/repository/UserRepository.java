package com.bupt.charging.repository;

import com.bupt.charging.entity.User;
import com.bupt.charging.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /** 按用户名查（登录用） */
    Optional<User> findByUsername(String username);

    /** 按角色查所有用户 */
    List<User> findByRole(UserRole role);

    /** 按手机号查 */
    Optional<User> findByPhone(String phone);

    /** 检查用户名是否已存在 */
    boolean existsByUsername(String username);
}
