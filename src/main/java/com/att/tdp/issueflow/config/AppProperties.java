package com.att.tdp.issueflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Escalation escalation, Uploads uploads) {

	public record Jwt(String secret, long expirationSeconds) {
	}

	public record Escalation(long intervalMs) {
	}

	public record Uploads(String dir) {
	}
}
