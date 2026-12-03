package com.saldoclaro.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app")
public record AppProperties(String zone, Jwt jwt, Otp otp, Storage storage) {
    public record Jwt(String secret, Duration expiration) {}
    public record Otp(boolean demoMode, String demoCode, Duration validity) {}
    public record Storage(String dir, long maxBytes) {}
}
