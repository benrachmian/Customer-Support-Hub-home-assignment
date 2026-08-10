package com.surense.supporthub.repository;

import com.surense.supporthub.entity.Role;
import com.surense.supporthub.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, UUID id);

    Page<User> findByAgent_Id(UUID agentId, Pageable pageable);

    Page<User> findByRole(Role role, Pageable pageable);
}
