package com.att.tdp.issueflow.security;

import com.att.tdp.issueflow.domain.User;
import com.att.tdp.issueflow.domain.UserRole;
import com.att.tdp.issueflow.exception.ForbiddenException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

	private SecurityUtils() {
	}

	public static AuthenticatedUser requireAuthenticatedUser() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser authenticatedUser)) {
			throw new BadCredentialsException("Not authenticated");
		}
		return authenticatedUser;
	}

	public static User requireCurrentUser() {
		return requireAuthenticatedUser().getUser();
	}

	public static Long requireCurrentUserId() {
		return requireCurrentUser().getId();
	}

	public static boolean isAdmin(User user) {
		return user.getRole() == UserRole.ADMIN;
	}

	public static boolean isAdmin() {
		return isAdmin(requireCurrentUser());
	}

	public static void requireAdmin() {
		if (!isAdmin()) {
			throw new ForbiddenException("Admin access required");
		}
	}
}
