package com.aishop.modules.user;

import com.aishop.infrastructure.persistence.repository.UserRepository;
import com.aishop.modules.user.dto.UpdateUserRequest;
import com.aishop.modules.user.dto.UserResponse;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 用户服务 — 管理用户信息与 ID 生成
 *
 * 职责：
 * 1. 用户信息查询与更新
 * 2. 用户 ID 生成（CUSTOMER → u + 数字，MERCHANT → m + 数字）
 *    启动时从数据库读取最大 userId 初始化计数器，防止与已有数据冲突
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;

    /**
     * 自增 ID 生成器（生产环境应使用分布式 ID 方案如 Snowflake）
     * 启动时从数据库最大 ID 初始化，防止与已有数据冲突
     */
    private final AtomicLong userIdCounter = new AtomicLong(10001);

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * 启动时从数据库读取最大 userId 数字部分，初始化计数器
     */
    @PostConstruct
    public void initUserIdCounter() {
        try {
            Long maxId = userRepository.findMaxUserIdNumeric();
            if (maxId != null && maxId > 0) {
                userIdCounter.set(maxId + 1);
                log.info("用户ID计数器已从数据库初始化: maxId={}, nextId=m{}/u{}", maxId, maxId + 1, maxId + 1);
            } else {
                log.info("用户ID计数器使用默认初始值: 10001");
            }
        } catch (Exception e) {
            log.warn("初始化用户ID计数器失败，使用默认值: {}", e.getMessage());
        }
    }

    /**
     * 生成下一个用户 ID
     *
     * @param role 用户角色（CUSTOMER / MERCHANT）
     * @return 格式化的用户 ID，如 u10002 / m10002
     */
    public String generateNextUserId(String role) {
        String prefix = "MERCHANT".equals(role) ? "m" : "u";
        synchronized (userIdCounter) {
            return prefix + userIdCounter.getAndIncrement();
        }
    }

    // ===== 用户信息查询与更新 =====

    public UserResponse getCurrentUser() {
        return sampleUser("Alice");
    }

    public UserResponse updateCurrentUser(UpdateUserRequest request) {
        String nickname = request.nickname() == null ? "Alice" : request.nickname();
        return new UserResponse(
                "u10001",
                "alice",
                request.phone() == null ? "13800000000" : request.phone(),
                "CUSTOMER",
                nickname,
                request.avatarUrl(),
                OffsetDateTime.now()
        );
    }

    private UserResponse sampleUser(String nickname) {
        return new UserResponse(
                "u10001",
                "alice",
                "13800000000",
                "CUSTOMER",
                nickname,
                "https://example.com/avatar.png",
                OffsetDateTime.now()
        );
    }
}
