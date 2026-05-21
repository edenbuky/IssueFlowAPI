package com.att.tdp.issueflow.dto;

import com.att.tdp.issueflow.domain.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
		@NotBlank @Size(max = 100) String username,
		@NotBlank @Email @Size(max = 255) String email,
		@NotBlank @Size(max = 255) String fullName,
		@NotNull UserRole role,
		@NotBlank @Size(min = 4, max = 100) String password) {
}
