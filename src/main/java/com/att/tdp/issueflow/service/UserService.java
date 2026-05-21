package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.User;
import com.att.tdp.issueflow.dto.CreateUserRequest;
import com.att.tdp.issueflow.dto.UpdateUserRequest;
import com.att.tdp.issueflow.dto.UserResponse;
import com.att.tdp.issueflow.exception.DuplicateResourceException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.UserRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final AuditLogService auditLogService;

	public UserService(
			UserRepository userRepository,
			PasswordEncoder passwordEncoder,
			AuditLogService auditLogService) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.auditLogService = auditLogService;
	}

	public UserResponse register(CreateUserRequest request) {
		if (userRepository.existsByUsername(request.username())) {
			throw new DuplicateResourceException("Username already exists: " + request.username());
		}
		if (userRepository.existsByEmail(request.email())) {
			throw new DuplicateResourceException("Email already exists: " + request.email());
		}

		User user = new User();
		user.setUsername(request.username());
		user.setEmail(request.email());
		user.setFullName(request.fullName());
		user.setRole(request.role());
		user.setPasswordHash(passwordEncoder.encode(request.password()));
		User saved = userRepository.save(user);
		auditLogService.recordUserAction(AuditAction.CREATE, AuditEntityType.USER, saved.getId(), Map.of(
				"username", saved.getUsername(),
				"email", saved.getEmail(),
				"role", saved.getRole().name()));
		return UserResponse.from(saved);
	}

	public UserResponse update(Long userId, UpdateUserRequest request) {
		request.validate();
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

		Map<String, Object> changes = new HashMap<>();
		if (request.fullName() != null) {
			changes.put("fullName", request.fullName());
			user.setFullName(request.fullName());
		}
		if (request.role() != null) {
			changes.put("role", request.role().name());
			user.setRole(request.role());
		}

		User saved = userRepository.save(user);
		auditLogService.recordUserAction(AuditAction.UPDATE, AuditEntityType.USER, saved.getId(), changes);
		return UserResponse.from(saved);
	}

	public void delete(Long userId) {
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
		userRepository.delete(user);
		auditLogService.recordUserAction(AuditAction.DELETE, AuditEntityType.USER, userId, Map.of(
				"username", user.getUsername()));
	}

	@Transactional(readOnly = true)
	public List<UserResponse> findAll() {
		return userRepository.findAll().stream().map(UserResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public UserResponse findById(Long userId) {
		return userRepository.findById(userId)
				.map(UserResponse::from)
				.orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
	}

	@Transactional(readOnly = true)
	public User findEntityByUsername(String username) {
		return userRepository.findByUsername(username)
				.orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
	}
}
