package com.surense.supporthub.security;

import com.surense.supporthub.entity.Role;
import com.surense.supporthub.entity.User;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * The caller, as seen by the rest of the application. Services take this
 * explicitly rather than reading SecurityContextHolder, so they stay testable
 * without a Spring context.
 */
@Getter
@RequiredArgsConstructor
public class AuthenticatedUser implements UserDetails {

    private final UUID id;
    private final String username;
    private final String password;
    private final Role role;

    public static AuthenticatedUser from(User user) {
        return new AuthenticatedUser(user.getId(), user.getUsername(), user.getPasswordHash(), user.getRole());
    }

    /** Spring Security's hasRole('AGENT') looks for the ROLE_ prefix. */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }
}
