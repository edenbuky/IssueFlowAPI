package com.att.tdp.issueflow.dto;

import com.att.tdp.issueflow.domain.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
		@NotBlank String username,
		@NotBlank String password) {
}
