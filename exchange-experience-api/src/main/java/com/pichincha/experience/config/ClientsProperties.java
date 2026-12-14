package com.pichincha.experience.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "clients")
public record ClientsProperties(Client gorest, Client support) {

    public record Client(String baseUrl, String token, int timeoutSeconds) {

        public Duration timeout() {
            return Duration.ofSeconds(timeoutSeconds);
        }

        public boolean hasToken() {
            return token != null && !token.isBlank();
        }
    }
}
