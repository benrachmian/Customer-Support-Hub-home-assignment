package com.surense.supporthub.security;

import com.surense.supporthub.entity.Role;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Without this the principal would be a raw {@link Jwt} and every controller
 * would have to dig claims out by hand. Rebuilding an AuthenticatedUser from the
 * token keeps the controller and service signatures identical to what they were
 * under any other authentication mechanism.
 */
@Component
public class AuthenticatedUserJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    public static final String USER_ID_CLAIM = "userId";
    public static final String ROLE_CLAIM = "role";

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        AuthenticatedUser principal = new AuthenticatedUser(
                UUID.fromString(jwt.getClaimAsString(USER_ID_CLAIM)),
                jwt.getSubject(),
                null,
                Role.valueOf(jwt.getClaimAsString(ROLE_CLAIM))
        );
        return new UsernamePasswordAuthenticationToken(principal, jwt, principal.getAuthorities());
    }
}
