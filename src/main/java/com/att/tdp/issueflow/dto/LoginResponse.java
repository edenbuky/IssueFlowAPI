package com.att.tdp.issueflow.dto;

public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
}
