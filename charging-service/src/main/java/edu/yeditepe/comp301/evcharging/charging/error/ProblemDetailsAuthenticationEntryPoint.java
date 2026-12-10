package edu.yeditepe.comp301.evcharging.charging.error;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/** 401 for a missing, malformed, expired or wrongly signed bearer token. */
@Component
public class ProblemDetailsAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ProblemResponseWriter writer;

    public ProblemDetailsAuthenticationEntryPoint(ProblemResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        boolean invalidToken = authException instanceof OAuth2AuthenticationException;
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE,
                invalidToken ? "Bearer error=\"invalid_token\"" : "Bearer");
        writer.write(request, response, HttpStatus.UNAUTHORIZED, "Unauthorized",
                invalidToken
                        ? "The access token is invalid or has expired. Please sign in again."
                        : "Authentication is required. Send a valid bearer token in the Authorization header.",
                invalidToken ? "INVALID_TOKEN" : "AUTHENTICATION_REQUIRED");
    }
}
