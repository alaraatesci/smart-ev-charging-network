package edu.yeditepe.comp301.station.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Optional CORS for a hosted demo where the frontend is served from another origin.
 * Local development and Docker Compose use a same-origin proxy (Vite / nginx), so the default is no CORS.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String[] allowedOrigins;

    public WebConfig(@Value("${app.cors.allowed-origins:}") String[] allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (allowedOrigins.length > 0 && !allowedOrigins[0].isBlank()) {
            registry.addMapping("/api/**").allowedOrigins(allowedOrigins).allowedMethods("GET");
        }
    }
}
