package com.surense.supporthub.bootstrap;

import com.surense.supporthub.entity.Role;
import com.surense.supporthub.entity.User;
import com.surense.supporthub.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Agents create customers, but nothing creates agents: the specification never
 * says who does, so there is no such endpoint and one has to exist up front.
 * Seeding here rather than in a Flyway migration keeps a BCrypt hash of a known
 * password out of the repository, and lets the app hash with the same encoder it
 * uses everywhere.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${supporthub.bootstrap.admin.username:admin}")
    private String adminUsername;

    @Value("${supporthub.bootstrap.admin.password:admin}")
    private String adminPassword;

    @Value("${supporthub.bootstrap.agent.username:agent}")
    private String agentUsername;

    @Value("${supporthub.bootstrap.agent.password:agent}")
    private String agentPassword;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedUsers() {
        createIfAbsent(adminUsername, adminPassword, "System Administrator",
                "admin@support-hub.local", Role.ADMIN);
        createIfAbsent(agentUsername, agentPassword, "Demo Agent",
                "agent@support-hub.local", Role.AGENT);
    }

    private void createIfAbsent(String username, String rawPassword, String fullName, String email, Role role) {
        if (userRepository.existsByUsername(username)) {
            log.debug("Bootstrap user '{}' already exists, leaving it alone", username);
            return;
        }
        userRepository.save(new User(username, passwordEncoder.encode(rawPassword), fullName, email, role, null));
        log.warn("Created bootstrap {} '{}' with the default password. Override "
                + "supporthub.bootstrap.* before deploying anywhere real.", role, username);
    }
}
