package com.att.tdp.issueflow.dto;

import com.att.tdp.issueflow.domain.UserRole;
import jakarta.validation.constraints.NotNull;

public record UpdateUserRequest(String fullName, UserRole role) {

	public boolean hasUpdates() {
		return fullName != null || role != null;
	}

	public void validate() {
		if (!hasUpdates()) {
			throw new IllegalArgumentException("At least one field must be provided");
		}
	}
}
