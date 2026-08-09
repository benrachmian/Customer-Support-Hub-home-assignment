package com.surense.supporthub.service;

import com.surense.supporthub.dto.LoginRequest;
import com.surense.supporthub.dto.LoginResponse;
import com.surense.supporthub.security.AuthenticatedUser;
import com.surense.supporthub.security.AuthenticatedUserJwtConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String ISSUER = "customer-support-hub";

    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;

    @Value("${supporthub.jwt.expiry-seconds:3600}")
    private long expirySeconds;

    @Override
    public LoginResponse login(LoginRequest request) {
        // Throws AuthenticationException on bad credentials, which the handler
        // turns into a 401 without revealing whether the username existed.
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));

        AuthenticatedUser user = (AuthenticatedUser) authentication.getPrincipal();
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(expirySeconds))
                .subject(user.getUsername())
                .claim(AuthenticatedUserJwtConverter.USER_ID_CLAIM, user.getId().toString())
                .claim(AuthenticatedUserJwtConverter.ROLE_CLAIM, user.getRole().name())
                .build();

        String token = jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", expirySeconds);
    }
}
