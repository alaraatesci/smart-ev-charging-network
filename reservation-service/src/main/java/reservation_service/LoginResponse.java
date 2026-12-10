package reservation_service;

import java.time.Instant;

/** Login result. {@code userId} equals the token's "sub" claim. */
public record LoginResponse(String accessToken, String tokenType, String userId, String email, Instant expiresAt) {
}
