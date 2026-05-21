package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.dto.CommentResponse;
import com.att.tdp.issueflow.dto.CreateCommentRequest;
import com.att.tdp.issueflow.dto.UpdateCommentRequest;
import com.att.tdp.issueflow.service.CommentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tickets/{ticketId}/comments")
public class CommentController {

	private final CommentService commentService;

	public CommentController(CommentService commentService) {
		this.commentService = commentService;
	}

	@GetMapping
	public List<CommentResponse> getComments(@PathVariable Long ticketId) {
		return commentService.findByTicket(ticketId);
	}

	@PostMapping
	public CommentResponse createComment(
			@PathVariable Long ticketId,
			@Valid @RequestBody CreateCommentRequest request) {
		return commentService.create(ticketId, request);
	}

	@PatchMapping("/{commentId}")
	public CommentResponse updateComment(
			@PathVariable Long ticketId,
			@PathVariable Long commentId,
			@RequestBody UpdateCommentRequest request) {
		return commentService.update(ticketId, commentId, request);
	}

	@DeleteMapping("/{commentId}")
	public void deleteComment(@PathVariable Long ticketId, @PathVariable Long commentId) {
		commentService.delete(ticketId, commentId);
	}
}
