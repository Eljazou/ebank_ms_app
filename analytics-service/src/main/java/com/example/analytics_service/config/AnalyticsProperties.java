package com.example.analytics_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties("analytics")
public record AnalyticsProperties(
        @DefaultValue("bank-operations") String operationsTopic,
        @DefaultValue("1m") Duration windowSize) {
}
