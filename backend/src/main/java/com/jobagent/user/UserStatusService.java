package com.jobagent.user;

import com.jobagent.config.UserStatusChecker;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class UserStatusService implements UserStatusChecker {
    private final UserRepository users;

    public UserStatusService(UserRepository users) { this.users = users; }

    @Override
    public boolean isActive(UUID userId) {
        return users.findById(userId).map(u -> "ACTIVE".equals(u.getStatus())).orElse(false);
    }
}
