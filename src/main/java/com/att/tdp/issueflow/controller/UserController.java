package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.dto.CreateUserRequest;
import com.att.tdp.issueflow.dto.MentionsPageResponse;
import com.att.tdp.issueflow.dto.UpdateUserRequest;
import com.att.tdp.issueflow.dto.UserResponse;
import com.att.tdp.issueflow.service.CommentService;
import com.att.tdp.issueflow.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users")
public class UserController {

	private final UserService userService;
	private final CommentService commentService;

	public UserController(UserService userService, CommentService commentService) {
		this.userService = userService;
		this.commentService = commentService;
	}

	@GetMapping
	public List<UserResponse> getAllUsers() {
		return userService.findAll();
	}

	@GetMapping("/{userId}")
	public UserResponse getUserById(@PathVariable Long userId) {
		return userService.findById(userId);
	}

	@GetMapping("/{userId}/mentions")
	public MentionsPageResponse getMentions(
			@PathVariable Long userId,
			@RequestParam(defaultValue = "1") int page,
			@RequestParam(defaultValue = "10") int pageSize) {
		return commentService.findMentionsForUser(userId, page, pageSize);
	}

	@PostMapping
	public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
		return userService.register(request);
	}

	@PreAuthorize("hasRole('ADMIN')")
	@PostMapping("/update/{userId}")
	public UserResponse updateUser(@PathVariable Long userId, @RequestBody UpdateUserRequest request) {
		return userService.update(userId, request);
	}

	@PreAuthorize("hasRole('ADMIN')")
	@DeleteMapping("/{userId}")
	public void deleteUser(@PathVariable Long userId) {
		userService.delete(userId);
	}
}
