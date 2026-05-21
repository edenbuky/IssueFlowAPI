package com.att.tdp.issueflow.dto;

import com.att.tdp.issueflow.domain.User;
import com.att.tdp.issueflow.domain.UserRole;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserResponse(Long id, String username, String email, String fullName, UserRole role) {

	public static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(), user.getRole());
	}
}
