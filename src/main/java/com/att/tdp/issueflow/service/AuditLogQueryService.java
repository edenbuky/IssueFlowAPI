package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.Attachment;
import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditActor;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.AuditLog;
import com.att.tdp.issueflow.domain.Comment;
import com.att.tdp.issueflow.domain.Ticket;
import com.att.tdp.issueflow.domain.TicketDependency;
import com.att.tdp.issueflow.dto.AuditLogResponse;
import com.att.tdp.issueflow.repository.AttachmentRepository;
import com.att.tdp.issueflow.repository.AuditLogRepository;
import com.att.tdp.issueflow.repository.CommentRepository;
import com.att.tdp.issueflow.repository.ProjectMemberRepository;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.TicketDependencyRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuditLogQueryService {

	private final AuditLogRepository auditLogRepository;
	private final AuthorizationService authorizationService;
	private final ProjectMemberRepository projectMemberRepository;
	private final ProjectRepository projectRepository;
	private final TicketRepository ticketRepository;
	private final CommentRepository commentRepository;
	private final AttachmentRepository attachmentRepository;
	private final TicketDependencyRepository ticketDependencyRepository;

	public AuditLogQueryService(
			AuditLogRepository auditLogRepository,
			AuthorizationService authorizationService,
			ProjectMemberRepository projectMemberRepository,
			ProjectRepository projectRepository,
			TicketRepository ticketRepository,
			CommentRepository commentRepository,
			AttachmentRepository attachmentRepository,
			TicketDependencyRepository ticketDependencyRepository) {
		this.auditLogRepository = auditLogRepository;
		this.authorizationService = authorizationService;
		this.projectMemberRepository = projectMemberRepository;
		this.projectRepository = projectRepository;
		this.ticketRepository = ticketRepository;
		this.commentRepository = commentRepository;
		this.attachmentRepository = attachmentRepository;
		this.ticketDependencyRepository = ticketDependencyRepository;
	}

	public List<AuditLogResponse> findFiltered(
			AuditEntityType entityType,
			Long entityId,
			AuditAction action,
			AuditActor actor) {
		Set<Long> accessibleProjectIds = accessibleProjectIds();
		return auditLogRepository.findFiltered(entityType, entityId, action, actor).stream()
				.filter(log -> authorizationService.isAdmin() || isLogAccessible(log, accessibleProjectIds))
				.map(AuditLogResponse::from)
				.toList();
	}

	private Set<Long> accessibleProjectIds() {
		Long userId = authorizationService.currentUserId();
		Set<Long> projectIds = new HashSet<>();
		projectRepository.findByOwnerIdAndDeletedAtIsNull(userId).forEach(p -> projectIds.add(p.getId()));
		projectMemberRepository.findByUserId(userId).forEach(m -> projectIds.add(m.getProjectId()));
		return projectIds;
	}

	private boolean isLogAccessible(AuditLog log, Set<Long> accessibleProjectIds) {
		Long projectId = resolveProjectId(log);
		return projectId != null && accessibleProjectIds.contains(projectId);
	}

	private Long resolveProjectId(AuditLog log) {
		return switch (log.getEntityType()) {
			case PROJECT -> log.getEntityId();
			case TICKET -> ticketRepository.findById(log.getEntityId()).map(Ticket::getProjectId).orElse(null);
			case COMMENT -> commentRepository.findById(log.getEntityId())
					.map(Comment::getTicketId)
					.flatMap(ticketRepository::findById)
					.map(Ticket::getProjectId)
					.orElse(null);
			case ATTACHMENT -> attachmentRepository.findById(log.getEntityId())
					.map(Attachment::getTicketId)
					.flatMap(ticketRepository::findById)
					.map(Ticket::getProjectId)
					.orElse(null);
			case TICKET_DEPENDENCY -> ticketDependencyRepository.findById(log.getEntityId())
					.map(TicketDependency::getTicketId)
					.flatMap(ticketRepository::findById)
					.map(Ticket::getProjectId)
					.orElse(null);
			case USER -> null;
		};
	}
}
