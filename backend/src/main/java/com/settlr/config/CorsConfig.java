package com.settlr.config;

import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

  private final String[] allowedOrigins;
  private final String[] allowedOriginPatterns;

  public CorsConfig(
      @Value("${settlr.cors.allowed-origin:http://localhost:5173}") String allowedOrigin,
      @Value("${settlr.cors.allowed-origin-patterns:}") String allowedOriginPatterns) {
    this.allowedOrigins = parseCommaSeparated(allowedOrigin);
    this.allowedOriginPatterns = parseCommaSeparated(allowedOriginPatterns);
  }

  @Override
  public void addCorsMappings(CorsRegistry registry) {
    CorsRegistration registration =
        registry
            .addMapping("/api/**")
            .allowedMethods("GET", "POST", "PATCH", "DELETE", "OPTIONS")
            .allowedHeaders("*")
            .allowCredentials(false)
            .maxAge(3600);
    if (allowedOrigins.length > 0) {
      registration.allowedOrigins(allowedOrigins);
    }
    if (allowedOriginPatterns.length > 0) {
      registration.allowedOriginPatterns(allowedOriginPatterns);
    }
  }

  private static String[] parseCommaSeparated(String value) {
    if (value == null || value.isBlank()) {
      return new String[0];
    }
    return Arrays.stream(value.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .toArray(String[]::new);
  }
}
