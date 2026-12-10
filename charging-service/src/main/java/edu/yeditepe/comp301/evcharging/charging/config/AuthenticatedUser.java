package edu.yeditepe.comp301.evcharging.charging.config;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Maps a verified JWT to the user ID used by this service. The claim name is configurable
 * (security.jwt.user-id-claim, default "sub") so the team contract can change without code changes.
 */
@Component
public class AuthenticatedUser {

    private final JwtProperties properties;

    public AuthenticatedUser(JwtProperties properties) {
        this.properties = properties;
    }

    public String userId(Jwt jwt) {
        return jwt.getClaimAsString(properties.userIdClaim());
    }
}
