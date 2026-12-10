package reservation_service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Issues and validates the team's JWTs.
 *
 * Team contract (shared with Charging and Billing, which validate the same tokens):
 * - algorithm HS256 with the shared JWT_SECRET (at least 32 bytes)
 * - "sub" = user ID as a string (Charging/Billing read the user from "sub")
 * - "email" and "userId" are extra claims for the frontend
 * - optional "iss" when JWT_ISSUER is set
 */
@Service
public class JwtService {

    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;
    private final String issuer;
    private final Duration expiration;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.issuer:}") String issuer,
                      @Value("${jwt.expiration:PT24H}") Duration expiration) {
        byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("jwt.secret (JWT_SECRET) must be at least " + MIN_SECRET_BYTES + " bytes");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.issuer = issuer;
        this.expiration = expiration;
    }

    public IssuedToken generateToken(User user) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(expiration);
        JwtBuilder builder = Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("userId", user.getId())
                .claim("email", user.getEmail())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt));
        if (StringUtils.hasText(issuer)) {
            builder.issuer(issuer);
        }
        // Force HS256: with a key longer than 32 bytes jjwt would otherwise pick HS384/HS512,
        // which Charging and Billing (HS256 decoders) would reject.
        String token = builder.signWith(key, Jwts.SIG.HS256).compact();
        return new IssuedToken(token, expiresAt);
    }

    public Long extractUserId(String token) {
        return Long.valueOf(getClaims(token).getSubject());
    }

    public boolean isTokenValid(String token) {
        try {
            Claims claims = getClaims(token);
            Long.valueOf(claims.getSubject());
            return !StringUtils.hasText(issuer) || issuer.equals(claims.getIssuer());
        } catch (Exception e) {
            return false;
        }
    }

    private Claims getClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public record IssuedToken(String token, Instant expiresAt) {
    }
}
