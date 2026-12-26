package com.hrms.dao;

import com.hrms.model.Page;
import com.hrms.model.User;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.Optional;

public interface UserDao {
    Optional<User> findById(int userId);
    Optional<User> findByIdForUpdate(Connection conn, int userId);
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email, Integer excludeUserId);
    int insert(Connection conn, User user);
    void updateLoginSuccess(int userId, LocalDateTime loginTime);
    void updateLoginFailure(int userId, int failedAttempts, LocalDateTime lockedUntil);
    void updatePassword(int userId, String passwordHash, boolean mustChangePassword);
    void updateActive(Connection conn, int userId, boolean active);
    void updateEmail(Connection conn, int userId, String email);
    int countActiveAdminsForUpdate(Connection conn);
    Page<User> search(String text, int page, int pageSize);
}
