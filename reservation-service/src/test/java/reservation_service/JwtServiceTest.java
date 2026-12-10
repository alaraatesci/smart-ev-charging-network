package reservation_service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    // 48 bytes: jjwt would choose HS384 for this key unless HS256 is forced.
    private static final String SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test
    void issuesHs256TokenWithUserIdAsSubject() {
        JwtService jwtService = new JwtService(SECRET, "", Duration.ofHours(1));
        User user = user(5L, "driver@example.com");

        String token = jwtService.generateToken(user).token();

        String header = new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]), StandardCharsets.UTF_8);
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        assertThat(header).contains("\"alg\":\"HS256\"");
        assertThat(payload).contains("\"sub\":\"5\"").contains("\"email\":\"driver@example.com\"");
        assertThat(jwtService.isTokenValid(token)).isTrue();
        assertThat(jwtService.extractUserId(token)).isEqualTo(5L);
    }

    @Test
    void rejectsTamperedTokensAndWrongIssuer() {
        JwtService jwtService = new JwtService(SECRET, "", Duration.ofHours(1));
        String token = jwtService.generateToken(user(1L, "a@example.com")).token();
        assertThat(jwtService.isTokenValid(token + "x")).isFalse();

        JwtService strict = new JwtService(SECRET, "smart-ev", Duration.ofHours(1));
        assertThat(strict.isTokenValid(token)).isFalse();
        assertThat(strict.isTokenValid(strict.generateToken(user(1L, "a@example.com")).token())).isTrue();
    }

    @Test
    void rejectsShortSecret() {
        assertThatThrownBy(() -> new JwtService("too-short", "", Duration.ofHours(1)))
                .isInstanceOf(IllegalStateException.class);
    }

    private static User user(Long id, String email) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setEmail(email);
        return user;
    }
}
