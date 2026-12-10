package edu.yeditepe.comp301.evcharging.charging.support;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/** Signed HS256 test tokens. Used only by tests; the secret matches application-test.yml. */
public final class TestJwts {

    public static final String TEST_SECRET = "test-only-secret-0123456789-abcdefghijklmnop";
    private static final String OTHER_SECRET = "a-completely-different-secret-9876543210-xyz";

    private TestJwts() {
    }

    public static String forUser(String userId) {
        return sign(TEST_SECRET, userId, Instant.now().plus(Duration.ofHours(1)));
    }

    public static String bearer(String userId) {
        return "Bearer " + forUser(userId);
    }

    public static String expiredForUser(String userId) {
        return sign(TEST_SECRET, userId, Instant.now().minus(Duration.ofMinutes(10)));
    }

    public static String signedWithWrongSecret(String userId) {
        return sign(OTHER_SECRET, userId, Instant.now().plus(Duration.ofHours(1)));
    }

    public static String withoutSubject() {
        return sign(TEST_SECRET, null, Instant.now().plus(Duration.ofHours(1)));
    }

    private static String sign(String secret, String subject, Instant expiresAt) {
        try {
            JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                    .issueTime(Date.from(expiresAt.minus(Duration.ofHours(2))))
                    .expirationTime(Date.from(expiresAt));
            if (subject != null) {
                claims.subject(subject);
            }
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.HS256).type(JOSEObjectType.JWT).build(), claims.build());
            jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
            return jwt.serialize();
        }
        catch (Exception ex) {
            throw new IllegalStateException("Could not sign test JWT", ex);
        }
    }
}
