package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.Comment;
import com.att.tdp.issueflow.domain.Mention;
import com.att.tdp.issueflow.domain.User;
import com.att.tdp.issueflow.dto.CommentResponse;
import com.att.tdp.issueflow.dto.CreateCommentRequest;
import com.att.tdp.issueflow.dto.MentionedUserResponse;
import com.att.tdp.issueflow.dto.MentionsPageResponse;
import com.att.tdp.issueflow.dto.UpdateCommentRequest;
import com.att.tdp.issueflow.exception.ConflictException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.CommentRepository;
import com.att.tdp.issueflow.repository.MentionRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CommentService {

	private final CommentRepository commentRepository;
	private final MentionRepository mentionRepository;
	private final UserRepository userRepository;
	private final TicketService ticketService;
	private final MentionService mentionService;
	private final AuditLogService auditLogService;
	private final AuthorizationService authorizationService;

	public CommentService(
			CommentRepository commentRepository,
			MentionRepository mentionRepository,
			UserRepository userRepository,
			TicketService ticketService,
			MentionService mentionService,
			AuditLogService auditLogService,
			AuthorizationService authorizationService) {
		this.commentRepository = commentRepository;
		this.mentionRepository = mentionRepository;
		this.userRepository = userRepository;
		this.ticketService = ticketService;
		this.mentionService = mentionService;
		this.auditLogService = auditLogService;
		this.authorizationService = authorizationService;
	}

	public CommentResponse create(Long ticketId, CreateCommentRequest request) {
		ticketService.findActiveEntity(ticketId);
		Long authorId = resolveAuthorId(request.authorId());

		List<User> mentionedUsers = mentionService.resolveMentionedUsers(request.content());

		Comment comment = new Comment();
		comment.setTicketId(ticketId);
		comment.setAuthorId(authorId);
		comment.setContent(request.content());
		comment.setCreatedAt(Instant.now());
		Comment saved = commentRepository.saveAndFlush(comment);

		saveMentions(saved.getId(), mentionedUsers);

		auditLogService.recordUserAction(AuditAction.CREATE, AuditEntityType.COMMENT, saved.getId(), Map.of(
				"ticketId", ticketId,
				"authorId", authorId));
		return toResponse(saved);
	}

	public CommentResponse update(Long ticketId, Long commentId, UpdateCommentRequest request) {
		request.validate();
		Comment comment = findCommentForTicket(ticketId, commentId);
		authorizationService.requireCommentModifyPermission(comment);

		if (!Objects.equals(comment.getVersion(), request.version())) {
			throw new ConflictException("Resource was modified by another user");
		}

		List<User> mentionedUsers = mentionService.resolveMentionedUsers(request.content());
		comment.setContent(request.content());
		Comment saved = commentRepository.saveAndFlush(comment);

		mentionRepository.deleteByCommentId(commentId);
		saveMentions(commentId, mentionedUsers);

		auditLogService.recordUserAction(AuditAction.UPDATE, AuditEntityType.COMMENT, saved.getId(), Map.of(
				"ticketId", ticketId));
		return toResponse(saved);
	}

	public void delete(Long ticketId, Long commentId) {
		Comment comment = findCommentForTicket(ticketId, commentId);
		authorizationService.requireCommentModifyPermission(comment);
		mentionRepository.deleteByCommentId(commentId);
		commentRepository.delete(comment);
		auditLogService.recordUserAction(AuditAction.DELETE, AuditEntityType.COMMENT, commentId, Map.of(
				"ticketId", ticketId));
	}

	@Transactional(readOnly = true)
	public List<CommentResponse> findByTicket(Long ticketId) {
		ticketService.findActiveEntity(ticketId);
		return commentRepository.findByTicketIdOrderByCreatedAtAsc(ticketId).stream()
				.map(this::toResponse)
				.toList();
	}

	@Transactional(readOnly = true)
	public MentionsPageResponse findMentionsForUser(Long userId, int page, int pageSize) {
		if (!userRepository.existsById(userId)) {
			throw new ResourceNotFoundException("User not found: " + userId);
		}

		List<Comment> comments = mentionRepository.findByUserId(userId).stream()
				.map(mention -> commentRepository.findById(mention.getCommentId()).orElseThrow())
				.sorted(Comparator.comparing(Comment::getCreatedAt).reversed())
				.toList();

		long total = comments.size();
		int safePage = Math.max(page, 1);
		int safePageSize = Math.max(pageSize, 1);
		int fromIndex = Math.min((safePage - 1) * safePageSize, comments.size());
		int toIndex = Math.min(fromIndex + safePageSize, comments.size());

		List<CommentResponse> pageData = comments.subList(fromIndex, toIndex).stream()
				.map(this::toResponse)
				.toList();

		return new MentionsPageResponse(pageData, total, safePage);
	}

	private Long resolveAuthorId(Long requestedAuthorId) {
		if (authorizationService.isAdmin()) {
			if (!userRepository.existsById(requestedAuthorId)) {
				throw new ResourceNotFoundException("Author not found: " + requestedAuthorId);
			}
			return requestedAuthorId;
		}
		return authorizationService.currentUserId();
	}

	private Comment findCommentForTicket(Long ticketId, Long commentId) {
		ticketService.findActiveEntity(ticketId);
		Comment comment = commentRepository.findById(commentId)
				.orElseThrow(() -> new ResourceNotFoundException("Comment not found: " + commentId));
		if (!comment.getTicketId().equals(ticketId)) {
			throw new ResourceNotFoundException("Comment not found for ticket: " + ticketId);
		}
		return comment;
	}

	private void saveMentions(Long commentId, List<User> mentionedUsers) {
		mentionedUsers.stream()
				.map(User::getId)
				.distinct()
				.forEach(userId -> mentionRepository.save(new Mention(commentId, userId)));
	}

	private CommentResponse toResponse(Comment comment) {
		List<MentionedUserResponse> mentionedUsers = mentionRepository.findByCommentId(comment.getId()).stream()
				.map(mention -> userRepository.findById(mention.getUserId()).orElseThrow())
				.map(user -> new MentionedUserResponse(user.getId(), user.getUsername(), user.getFullName()))
				.toList();

		return new CommentResponse(
				comment.getId(),
				comment.getTicketId(),
				comment.getAuthorId(),
				comment.getContent(),
				mentionedUsers,
				comment.getVersion());
	}
}
