package edu.yeditepe.comp301.evcharging.charging.config;

import jakarta.validation.constraints.NotBlank;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * JWT verification settings. The token issuer (Reservation Service / login, owned by Student 2)
 * must sign tokens with the same HS256 secret.
 *
 * @param secret      shared HS256 secret, at least 32 bytes (environment variable JWT_SECRET)
 * @param issuer      expected "iss" claim; issuer validation is skipped when empty
 * @param audience    expected "aud" value; audience validation is skipped when empty
 * @param userIdClaim claim that carries the user ID (default "sub")
 */
@Validated
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(
        @NotBlank String secret,
        String issuer,
        String audience,
        @DefaultValue("sub") String userIdClaim) {
}
