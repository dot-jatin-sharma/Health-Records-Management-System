package com.hrms.service.fake;

import com.hrms.dao.UserDao;
import com.hrms.exception.DuplicateException;
import com.hrms.model.Page;
import com.hrms.model.Role;
import com.hrms.model.User;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FakeUserDao implements UserDao {

    private final List<User> users = new ArrayList<>();
    private int seq = 1;

    public void add(User user) {
        if (user.getUserId() == 0) {
            user.setUserId(seq++);
        } else if (user.getUserId() >= seq) {
            seq = user.getUserId() + 1;
        }
        users.add(user);
    }

    @Override
    public Optional<User> findById(int userId) {
        return users.stream().filter(u -> u.getUserId() == userId).findFirst();
    }

    @Override
    public Optional<User> findByIdForUpdate(Connection conn, int userId) {
        return findById(userId);
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return users.stream().filter(u -> u.getUsername().equals(username)).findFirst();
    }

    @Override
    public boolean existsByUsername(String username) {
        return users.stream().anyMatch(u -> u.getUsername().equals(username));
    }

    @Override
    public boolean existsByEmail(String email, Integer excludeUserId) {
        return users.stream().anyMatch(u -> u.getEmail().equals(email)
                && (excludeUserId == null || u.getUserId() != excludeUserId));
    }

    @Override
    public int insert(Connection conn, User user) {
        if (existsByUsername(user.getUsername())) {
            throw new DuplicateException("Username '" + user.getUsername() + "' is already taken.");
        }
        if (existsByEmail(user.getEmail(), null)) {
            throw new DuplicateException("Email '" + user.getEmail() + "' is already registered.");
        }
        user.setUserId(seq++);
        users.add(user);
        return user.getUserId();
    }

    @Override
    public void updateLoginSuccess(int userId, LocalDateTime loginTime) {
        findById(userId).ifPresent(u -> {
            u.setFailedAttempts(0);
            u.setLockedUntil(null);
            u.setLastLogin(loginTime);
        });
    }

    @Override
    public void updateLoginFailure(int userId, int failedAttempts, LocalDateTime lockedUntil) {
        findById(userId).ifPresent(u -> {
            u.setFailedAttempts(failedAttempts);
            u.setLockedUntil(lockedUntil);
        });
    }

    @Override
    public void updatePassword(int userId, String passwordHash, boolean mustChangePassword) {
        findById(userId).ifPresent(u -> {
            u.setPasswordHash(passwordHash);
            u.setMustChangePassword(mustChangePassword);
        });
    }

    @Override
    public void updateActive(Connection conn, int userId, boolean active) {
        findById(userId).ifPresent(u -> u.setActive(active));
    }

    @Override
    public void updateEmail(Connection conn, int userId, String email) {
        if (existsByEmail(email, userId)) {
            throw new DuplicateException("Email '" + email + "' is already registered.");
        }
        findById(userId).ifPresent(u -> u.setEmail(email));
    }

    @Override
    public int countActiveAdminsForUpdate(Connection conn) {
        return (int) users.stream().filter(u -> u.getRole() == Role.ADMIN && u.isActive()).count();
    }

    @Override
    public Page<User> search(String text, int page, int pageSize) {
        String q = text == null ? "" : text.trim().toLowerCase();
        List<User> filtered = users.stream()
                .filter(u -> u.getUsername().toLowerCase().contains(q)
                        || u.getRole().name().toLowerCase().contains(q))
                .toList();
        int from = Math.max(0, (page - 1) * pageSize);
        if (from >= filtered.size()) {
            return new Page<>(List.of(), false);
        }
        int to = Math.min(filtered.size(), from + pageSize);
        return new Page<>(filtered.subList(from, to), filtered.size() > to);
    }
}
